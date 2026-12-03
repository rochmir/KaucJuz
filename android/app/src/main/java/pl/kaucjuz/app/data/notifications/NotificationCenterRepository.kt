package pl.kaucjuz.app.data.notifications

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.kaucjuz.app.BuildConfig
import pl.kaucjuz.app.data.remote.ApiErrorType
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.AuthRepository
import pl.kaucjuz.app.data.repository.FriendRepository
import pl.kaucjuz.app.data.repository.GroupRepository
import pl.kaucjuz.app.data.repository.INVITE_GROUP
import pl.kaucjuz.app.data.repository.InviteRepository
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.ReportRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.data.update.UpdateRepository
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.VoucherStatus
import pl.kaucjuz.app.util.Dates
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class NotificationRefreshResult(
    val skipped: Boolean = false,
    val anySucceeded: Boolean = false,
    val hadNetworkError: Boolean = false,
)

/**
 * Lokalne centrum powiadomień: łączy obserwowane źródła z historią zapisaną w [NotificationStore]
 * oraz porównuje stany z poprzednim odświeżeniem bez dodatkowych tabel na serwerze.
 */
@Singleton
class NotificationCenterRepository @Inject constructor(
    private val sessionStore: SessionStore,
    private val authRepository: AuthRepository,
    private val voucherRepository: VoucherRepository,
    private val networkRepository: NetworkRepository,
    private val inviteRepository: InviteRepository,
    private val friendRepository: FriendRepository,
    private val groupRepository: GroupRepository,
    private val reportRepository: ReportRepository,
    private val updateRepository: UpdateRepository,
    private val notificationStore: NotificationStore,
) {
    companion object {
        const val MIN_REFRESH_INTERVAL_MS = 60_000L
    }

    private val refreshMutex = Mutex()
    private var lastRefreshUserId: String? = null
    private var lastRefreshToken: String? = null
    private var lastRefreshAt: Long = 0L

    @OptIn(ExperimentalCoroutinesApi::class)
    private val persistedForCurrentUser: Flow<Pair<String?, PersistedNotificationState>> =
        sessionStore.session
            .map { it?.userId }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) {
                    flowOf(null to PersistedNotificationState())
                } else {
                    notificationStore.observe(userId).map { userId to it }
                }
            }

    val notifications: Flow<List<AppNotification>> = combine(
        persistedForCurrentUser,
        inviteRepository.invites,
        combine(
            voucherRepository.observeWalletVouchers(),
            networkRepository.observe(),
        ) { vouchers, networks -> vouchers to networks },
        combine(
            updateRepository.available,
            authRepository.user,
        ) { availableUpdate, user -> availableUpdate to user },
    ) { (userId, persisted), invites, (vouchers, networks), (availableUpdate, user) ->
        if (userId == null) {
            emptyList()
        } else {
            val safeUser = user?.takeIf { it.id == userId }
            buildNotificationList(
                persisted = persisted,
                invites = invites.odebrane,
                walletVouchers = vouchers,
                networks = networks,
                availableUpdate = availableUpdate,
                currentVersionCode = BuildConfig.VERSION_CODE,
                user = safeUser,
                today = LocalDate.now(),
            )
        }
    }.distinctUntilChanged()

    val unreadCount: Flow<Int> = notifications
        .map { list -> list.count { it.unread } }
        .distinctUntilChanged()

    suspend fun refresh(force: Boolean = false): NotificationRefreshResult = refreshMutex.withLock {
        val session = sessionStore.currentSession
            ?: return NotificationRefreshResult(skipped = true)
        val userId = session.userId
        val now = System.currentTimeMillis()
        if (!force && lastRefreshUserId == userId && lastRefreshToken == session.token && now - lastRefreshAt < MIN_REFRESH_INTERVAL_MS) {
            syncLiveTimestampsOnly(userId, now)
            return NotificationRefreshResult(skipped = true)
        }

        val outcome = coroutineScope {
            val invitesJob = async { inviteRepository.refresh() }
            val friendsJob = async { friendRepository.refresh() }
            val receivedJob = async { friendRepository.refreshReceived(force = true) }
            val groupJob = async { groupRepository.refresh() }
            val reportsJob = async { reportRepository.mine() }
            val updateJob = async { updateRepository.check(force = force) }
            val meJob = if (authRepository.user.value == null) async { authRepository.refreshMe() } else null

            val invitesRes = invitesJob.await()
            val friendsRes = friendsJob.await()
            val receivedRes = receivedJob.await()
            val groupRes = groupJob.await()
            val reportsRes = reportsJob.await()
            updateJob.await()
            meJob?.await()

            if (sessionStore.currentSession?.userId != userId) {
                return@coroutineScope NotificationRefreshResult(skipped = true)
            }

            val friendsState = when (friendsRes) {
                is ApiResult.Success -> RemoteState.Known(friendsRes.data)
                else -> RemoteState.Unknown
            }
            val groupState = when (groupRes) {
                is ApiResult.Success -> RemoteState.Known(groupRes.data)
                is ApiResult.Error -> {
                    if (groupRes.type == ApiErrorType.NOT_FOUND) RemoteState.Known(null)
                    else RemoteState.Unknown
                }
                is ApiResult.NetworkError -> RemoteState.Unknown
            }
            val receivedState = if (receivedRes != null) {
                RemoteState.Known(friendRepository.received.value)
            } else {
                RemoteState.Unknown
            }
            val reportsState = when (reportsRes) {
                is ApiResult.Success -> RemoteState.Known(reportsRes.data)
                else -> RemoteState.Unknown
            }

            val activeLiveIds = collectActiveLiveIds()
            val diffInput = NotificationDiffInput(
                friends = friendsState,
                group = groupState,
                received = receivedState,
                reports = reportsState,
                activeLiveIds = activeLiveIds,
            )

            val writeTime = System.currentTimeMillis()
            notificationStore.update(userId) { prev ->
                applyNotificationDiff(
                    currentUserId = userId,
                    previous = prev,
                    input = diffInput,
                    now = writeTime,
                )
            }

            val anySucceeded = invitesRes is ApiResult.Success ||
                friendsRes is ApiResult.Success ||
                receivedRes != null ||
                groupState is RemoteState.Known ||
                reportsRes is ApiResult.Success

            val hadNetworkError = invitesRes is ApiResult.NetworkError ||
                friendsRes is ApiResult.NetworkError ||
                groupRes is ApiResult.NetworkError ||
                reportsRes is ApiResult.NetworkError

            if (anySucceeded) {
                lastRefreshUserId = userId
                lastRefreshToken = session.token
                lastRefreshAt = writeTime
            }

            NotificationRefreshResult(
                skipped = false,
                anySucceeded = anySucceeded,
                hadNetworkError = hadNetworkError,
            )
        }

        outcome
    }

    suspend fun markRead(notificationId: String) {
        val userId = sessionStore.currentSession?.userId ?: return
        notificationStore.markRead(userId, listOf(notificationId))
    }

    suspend fun markAllRead(notificationIds: Collection<String>) {
        val userId = sessionStore.currentSession?.userId ?: return
        notificationStore.markRead(userId, notificationIds)
    }

    suspend fun acceptInvite(inviteId: String, type: String): ApiResult<Unit> {
        val userId = sessionStore.currentSession?.userId ?: return ApiResult.Error(message = "Brak sesji")
        val result = inviteRepository.accept(inviteId, type)
        if (result is ApiResult.Success && sessionStore.currentSession?.userId == userId) {
            notificationStore.markRead(userId, listOf(inviteNotificationId(inviteId)))
            // Zaktualizuj punkt odniesienia, aby własne przyjęcie zaproszenia nie tworzyło zbędnego powiadomienia.
            notificationStore.update(userId) { prev ->
                if (type == INVITE_GROUP) {
                    val g = groupRepository.group.value
                    prev.copy(
                        initializedGroup = true,
                        group = g?.let {
                            GroupSnapshot(
                                id = it.id,
                                name = it.name,
                                adminId = it.adminId,
                                members = it.members.map { m ->
                                    GroupMemberSnapshot(
                                        id = m.id,
                                        name = "${m.firstName} ${m.lastName}".trim().ifEmpty { "?" },
                                        joinedAt = m.joinedAt,
                                    )
                                },
                            )
                        },
                    )
                } else {
                    prev.copy(
                        initializedFriends = true,
                        friends = friendRepository.friends.value.map { FriendSnapshot(it.id, it.name) },
                    )
                }
            }
        }
        return result
    }

    suspend fun declineInvite(inviteId: String): ApiResult<Unit> {
        val userId = sessionStore.currentSession?.userId ?: return ApiResult.Error(message = "Brak sesji")
        val result = inviteRepository.delete(inviteId)
        if (result is ApiResult.Success && sessionStore.currentSession?.userId == userId) {
            notificationStore.markRead(userId, listOf(inviteNotificationId(inviteId)))
        }
        return result
    }

    suspend fun onLeftGroup() {
        val userId = sessionStore.currentSession?.userId ?: return
        notificationStore.update(userId) { prev ->
            prev.copy(initializedGroup = true, group = null)
        }
    }

    suspend fun onFriendAdded(friend: Friend) {
        val userId = sessionStore.currentSession?.userId ?: return
        notificationStore.update(userId) { prev ->
            if (!prev.initializedFriends) return@update prev
            val updated = prev.friends.filterNot { it.id == friend.id } + FriendSnapshot(friend.id, friend.name)
            prev.copy(friends = updated)
        }
    }

    suspend fun clearForUser(userId: String) {
        notificationStore.clear(userId)
        if (lastRefreshUserId == userId) {
            lastRefreshUserId = null
            lastRefreshToken = null
            lastRefreshAt = 0L
        }
    }

    private suspend fun syncLiveTimestampsOnly(userId: String, now: Long) {
        val activeLiveIds = collectActiveLiveIds()
        if (activeLiveIds.isEmpty()) return
        notificationStore.update(userId) { prev ->
            val updated = mergeLiveTimestamps(prev.firstSeenTimestamps, activeLiveIds, now)
            if (updated == prev.firstSeenTimestamps) prev else prev.copy(firstSeenTimestamps = updated)
        }
    }

    private suspend fun collectActiveLiveIds(): Set<String> {
        val ids = LinkedHashSet<String>()
        for (invite in inviteRepository.invites.value.odebrane) {
            ids += inviteNotificationId(invite.id)
        }
        val release = updateRepository.available.value
        if (release != null && release.code > BuildConfig.VERSION_CODE) {
            ids += updateNotificationId(release.code)
        }
        val user = authRepository.user.value
        if (user != null && !user.profileComplete) {
            ids += INCOMPLETE_PROFILE_NOTIFICATION_ID
        }
        val today = LocalDate.now()
        val vouchers = runCatching { voucherRepository.observeWalletVouchers().first() }.getOrDefault(emptyList())
        for (voucher in vouchers) {
            if (voucher.used || voucher.deleted) continue
            val expiry = voucher.expiry?.trim().takeIf { !it.isNullOrEmpty() } ?: continue
            if (Dates.calculateStatus(voucher.used, expiry, today) == VoucherStatus.EXPIRING) {
                ids += expiringVoucherNotificationId(voucher.id, expiry)
            }
        }
        return ids
    }
}
