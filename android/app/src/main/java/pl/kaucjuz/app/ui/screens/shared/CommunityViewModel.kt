package pl.kaucjuz.app.ui.screens.shared

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.remote.ApiErrorType
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.dto.SentInviteDto
import pl.kaucjuz.app.data.repository.AuthRepository
import pl.kaucjuz.app.data.repository.FriendRepository
import pl.kaucjuz.app.data.repository.GroupRepository
import pl.kaucjuz.app.data.repository.INVITE_FRIEND
import pl.kaucjuz.app.data.repository.INVITE_GROUP
import pl.kaucjuz.app.data.repository.InviteRepository
import pl.kaucjuz.app.data.repository.ShareRepository
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.Group
import pl.kaucjuz.app.domain.model.GroupInvitePreview
import pl.kaucjuz.app.domain.model.Share
import javax.inject.Inject

sealed interface InvitePreviewState {
    data object Idle : InvitePreviewState
    data object Loading : InvitePreviewState
    data class Ready(val preview: GroupInvitePreview) : InvitePreviewState
    data class Failed(val message: String?) : InvitePreviewState
}

sealed interface InviteDialogError {
    data class Message(@StringRes val resId: Int) : InviteDialogError
    data class Text(val text: String) : InviteDialogError
}

data class CommunityUiState(
    val userId: String? = null,
    val group: Group? = null,
    val isAdmin: Boolean = false,
    val shares: List<Share> = emptyList(),
    val sharedVoucherCount: Int = 0,
    val friendCount: Int = 0,
    val receivedCount: Int = 0,
    val friends: List<Friend> = emptyList(),
    val sentInvites: List<SentInviteDto> = emptyList(),
    val inviteDialogError: InviteDialogError? = null,
    val isRefreshing: Boolean = false,
    val isBusy: Boolean = false,
    val preview: InvitePreviewState = InvitePreviewState.Idle,
)

sealed interface CommunityEvent {
    data class Message(@StringRes val resId: Int) : CommunityEvent
    data class Text(val text: String) : CommunityEvent
}

@HiltViewModel
class CommunityViewModel @Inject constructor(
    private val groupRepository: GroupRepository,
    private val shareRepository: ShareRepository,
    private val authRepository: AuthRepository,
    private val friendRepository: FriendRepository,
    private val inviteRepository: InviteRepository,
) : ViewModel() {

    private data class Local(
        val refreshing: Boolean = false,
        val busy: Boolean = false,
        val preview: InvitePreviewState = InvitePreviewState.Idle,
        val inviteDialogError: InviteDialogError? = null,
    )

    private val local = MutableStateFlow(Local())
    private val eventChannel = Channel<CommunityEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    val uiState: StateFlow<CommunityUiState> = combine(
        groupRepository.group,
        shareRepository.observe(),
        authRepository.sessionFlow,
        local,
        combine(
            friendRepository.friends,
            friendRepository.received,
            inviteRepository.invites,
        ) { f, r, inv -> Triple(f, r, inv) },
    ) { group, shares, session, l, (friends, received, invites) ->
        val userId = session?.userId
        val now = System.currentTimeMillis()
        CommunityUiState(
            userId = userId,
            group = group,
            isAdmin = userId != null && group?.adminId == userId,
            shares = shares.sortedWith(
                compareBy<Share> { !isActive(it) }.thenByDescending { it.createdAt },
            ),
            sharedVoucherCount = countUniqueActiveSharedVouchers(shares, now),
            friendCount = friends.size,
            receivedCount = received.sumOf { s -> s.vouchers.count { !it.used } },
            friends = friends,
            sentInvites = invites.wyslane,
            inviteDialogError = l.inviteDialogError,
            isRefreshing = l.refreshing,
            isBusy = l.busy,
            preview = l.preview,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CommunityUiState())

    fun onResume() {
        refresh(silent = true)
    }

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) local.update { it.copy(refreshing = true) }
            val g = groupRepository.refresh()
            val s = shareRepository.refresh()
            friendRepository.refresh()
            friendRepository.refreshReceived(force = !silent)
            inviteRepository.refresh()
            local.update { it.copy(refreshing = false) }
            if (!silent) {
                reportFailure(g)
                if (g !is ApiResult.NetworkError) reportFailure(s)
            }
        }
    }

    // ---- Grupa ----

    fun createGroup(name: String, onDone: () -> Unit) =
        action(R.string.community_toast_group_created, onDone) { groupRepository.create(name) }

    fun rename(name: String, onDone: () -> Unit) =
        action(R.string.community_toast_renamed, onDone) { groupRepository.rename(name) }

    fun join(code: String, onDone: () -> Unit) =
        action(R.string.community_toast_joined, onDone) { groupRepository.join(code) }

    fun leave(onDone: () -> Unit) =
        action(R.string.community_toast_left, onDone) { groupRepository.leave() }

    fun removeMember(memberId: String) =
        action(R.string.community_toast_member_removed) { groupRepository.removeMember(memberId) }

    fun transferAdmin(memberId: String) =
        action(R.string.community_toast_admin_transferred) { groupRepository.transferAdmin(memberId) }

    fun createInvite() =
        action(R.string.community_toast_invite_created) { groupRepository.createInvite() }

    fun revokeInvite() =
        action(R.string.community_toast_invite_revoked) { groupRepository.revokeInvite() }

    fun sendGroupInvite(friendId: String) =
        directInviteAction(
            type = INVITE_GROUP,
            inDialog = true,
            successMessage = R.string.invites05_toast_sent,
        ) { inviteRepository.send(INVITE_GROUP, friendId) }

    fun sendFriendInvite(userId: String) =
        directInviteAction(
            type = INVITE_FRIEND,
            inDialog = false,
            successMessage = R.string.invites05_toast_sent,
        ) { inviteRepository.send(INVITE_FRIEND, userId) }

    fun withdrawInvite(inviteId: String, inDialog: Boolean = true) =
        directInviteAction(
            type = INVITE_GROUP,
            inDialog = inDialog,
            successMessage = R.string.invites05_toast_withdrawn,
        ) { inviteRepository.delete(inviteId) }

    fun clearInviteDialogError() {
        local.update { it.copy(inviteDialogError = null) }
    }

    private fun directInviteAction(
        type: String,
        inDialog: Boolean,
        @StringRes successMessage: Int,
        block: suspend () -> ApiResult<Unit>,
    ) {
        if (local.value.busy) return
        viewModelScope.launch {
            local.update {
                it.copy(
                    busy = true,
                    inviteDialogError = if (inDialog) null else it.inviteDialogError,
                )
            }
            val result = block()
            if (result is ApiResult.Error && result.type == ApiErrorType.ALREADY_ADDED) {
                if (type == INVITE_GROUP) groupRepository.refresh() else friendRepository.refresh()
            }
            local.update { it.copy(busy = false) }
            if (result is ApiResult.Success) {
                eventChannel.trySend(CommunityEvent.Message(successMessage))
            } else {
                reportInviteFailure(result, type, inDialog)
            }
        }
    }

    private fun reportInviteFailure(result: ApiResult<*>, type: String, inDialog: Boolean) {
        when (result) {
            is ApiResult.NetworkError -> {
                if (inDialog) {
                    local.update { it.copy(inviteDialogError = InviteDialogError.Message(R.string.community_toast_network)) }
                } else {
                    eventChannel.trySend(CommunityEvent.Message(R.string.community_toast_network))
                }
            }
            is ApiResult.Error -> {
                val resId = when {
                    result.type == ApiErrorType.ALREADY_ADDED &&
                        (result.message.isBlank() || result.message == ApiErrorType.ALREADY_ADDED.defaultMessage) ->
                        if (type == INVITE_GROUP) {
                            R.string.invites05_error_already_invited_or_member
                        } else {
                            R.string.invites05_error_already_friend_or_invited
                        }
                    result.type == ApiErrorType.GROUP_FULL &&
                        (result.message.isBlank() || result.message == ApiErrorType.GROUP_FULL.defaultMessage) ->
                        R.string.invites05_error_group_full
                    else -> null
                }
                if (inDialog) {
                    val dialogError = if (resId != null) {
                        InviteDialogError.Message(resId)
                    } else {
                        InviteDialogError.Text(result.message.ifBlank { result.type.defaultMessage })
                    }
                    local.update { it.copy(inviteDialogError = dialogError) }
                } else if (resId != null) {
                    eventChannel.trySend(CommunityEvent.Message(resId))
                } else {
                    eventChannel.trySend(CommunityEvent.Text(result.message.ifBlank { result.type.defaultMessage }))
                }
            }
            is ApiResult.Success -> Unit
        }
    }

    private var previewJob: Job? = null

    fun previewInvite(code: String) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            local.update { it.copy(preview = InvitePreviewState.Loading) }
            val state = when (val r = groupRepository.previewInvite(code)) {
                is ApiResult.Success -> InvitePreviewState.Ready(r.data)
                is ApiResult.Error -> InvitePreviewState.Failed(r.type.defaultMessage)
                is ApiResult.NetworkError -> InvitePreviewState.Failed(null)
            }
            local.update { it.copy(preview = state) }
        }
    }

    fun clearPreview() {
        previewJob?.cancel()
        local.update { it.copy(preview = InvitePreviewState.Idle) }
    }

    // ---- Linki ----

    fun revokeShare(id: String) =
        action(R.string.community_toast_link_revoked) { shareRepository.revoke(id) }

    fun toast(@StringRes resId: Int) {
        eventChannel.trySend(CommunityEvent.Message(resId))
    }

    // ---- wspolne ----

    private fun <T> action(
        @StringRes successMessage: Int,
        onDone: () -> Unit = {},
        block: suspend () -> ApiResult<T>,
    ) {
        if (local.value.busy) return
        viewModelScope.launch {
            local.update { it.copy(busy = true) }
            val result = block()
            local.update { it.copy(busy = false) }
            if (result is ApiResult.Success) {
                eventChannel.trySend(CommunityEvent.Message(successMessage))
                onDone()
            } else {
                reportFailure(result)
            }
        }
    }

    private fun reportFailure(result: ApiResult<*>) {
        when (result) {
            is ApiResult.Error -> eventChannel.trySend(
                CommunityEvent.Text(result.message.ifBlank { result.type.defaultMessage }),
            )
            is ApiResult.NetworkError -> eventChannel.trySend(CommunityEvent.Message(R.string.community_toast_network))
            is ApiResult.Success -> Unit
        }
    }

    private fun isActive(s: Share) = !s.revoked && s.expiresAt > System.currentTimeMillis()
}

/** Liczba unikalnych bonów w aktywnych (nieunieważnionych i niewygasłych) udostępnieniach. */
internal fun countUniqueActiveSharedVouchers(
    shares: List<Share>,
    now: Long = System.currentTimeMillis(),
): Int = shares.asSequence()
    .filter { !it.revoked && it.expiresAt > now }
    .flatMap { it.voucherIds.asSequence() }
    .distinct()
    .count()

/** Znajomi, których można zaprosić do grupy (jeszcze nie są jej członkami). */
internal fun invitableFriendsForGroup(friends: List<Friend>, group: Group?): List<Friend> {
    val memberIds = group?.members?.mapTo(HashSet()) { it.id }.orEmpty()
    return friends.filterNot { it.id in memberIds }
}

/** Mapa oczekujących wysłanych zaproszeń danego typu po id adresata. */
internal fun sentInvitesByRecipient(sent: List<SentInviteDto>, type: String): Map<String, SentInviteDto> =
    sent.filter { it.typ == type }.associateBy { it.dla }

/** Czy członka grupy można zaprosić do znajomych (nie jest mną ani moim znajomym). */
internal fun canInviteMemberAsFriend(
    memberId: String,
    currentUserId: String?,
    friendIds: Set<String>,
): Boolean = currentUserId != null && memberId != currentUserId && memberId !in friendIds
