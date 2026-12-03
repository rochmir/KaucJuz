package pl.kaucjuz.app.data.notifications

import pl.kaucjuz.app.data.remote.dto.ReceivedInviteDto
import pl.kaucjuz.app.data.repository.Report
import pl.kaucjuz.app.data.repository.ReportStatus
import pl.kaucjuz.app.data.repository.ReportType
import pl.kaucjuz.app.data.update.AppRelease
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.Group
import pl.kaucjuz.app.domain.model.GroupMember
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.ReceivedShare
import pl.kaucjuz.app.domain.model.User
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.domain.model.VoucherStatus
import pl.kaucjuz.app.util.Dates
import java.time.LocalDate

data class NotificationDiffInput(
    val friends: RemoteState<List<Friend>> = RemoteState.Unknown,
    val group: RemoteState<Group?> = RemoteState.Unknown,
    val received: RemoteState<List<ReceivedShare>> = RemoteState.Unknown,
    val reports: RemoteState<List<Report>> = RemoteState.Unknown,
    val activeLiveIds: Set<String> = emptySet(),
)

/**
 * Czysta funkcja wyznaczająca nowe zdarzenia powiadomień przez porównanie bieżącego stanu
 * z poprzednio zapisanym stanem lokalnym.
 *
 * - Przy pierwszym uruchomieniu (flaga `initialized* == false`) zapisuje stan bazowy bez zgłaszania
 *   istniejących znajomych, członków grupy ani starych zgłoszeń jako nowych zdarzeń.
 * - Błąd sieci ([RemoteState.Unknown]) nie nadpisuje poprzedniego stanu i nie generuje fałszywych zdarzeń.
 * - Nie zapisuje kodów bonów ani adresów e-mail.
 */
fun applyNotificationDiff(
    currentUserId: String,
    previous: PersistedNotificationState,
    input: NotificationDiffInput,
    now: Long,
    maxHistory: Int = MAX_NOTIFICATION_HISTORY,
): PersistedNotificationState {
    val newEvents = mutableListOf<PersistedNotification>()

    var nextInitFriends = previous.initializedFriends
    var nextFriends = previous.friends
    if (input.friends is RemoteState.Known) {
        val currentFriends = input.friends.value
        if (!previous.initializedFriends) {
            nextInitFriends = true
        } else {
            val prevIds = previous.friends.mapTo(HashSet()) { it.id }
            for (friend in currentFriends) {
                if (friend.id !in prevIds) {
                    newEvents += PersistedNotification(
                        id = "friend_added_${friend.id}_${friend.since}",
                        kind = PersistedNotificationKind.NEW_FRIEND,
                        timestamp = friend.since.takeIf { it > 0L } ?: now,
                        titleArg = friend.name,
                    )
                }
            }
        }
        nextFriends = currentFriends.map { FriendSnapshot(id = it.id, name = it.name) }
    }

    var nextInitGroup = previous.initializedGroup
    var nextGroup = previous.group
    if (input.group is RemoteState.Known) {
        val currGroup = input.group.value?.toSnapshot()
        if (!previous.initializedGroup) {
            nextInitGroup = true
        } else {
            val prevGroup = previous.group
            when {
                prevGroup != null && currGroup == null -> {
                    newEvents += PersistedNotification(
                        id = "group_removed_${prevGroup.id}_$now",
                        kind = PersistedNotificationKind.GROUP_REMOVED_ME,
                        timestamp = now,
                        titleArg = prevGroup.name,
                    )
                }
                prevGroup != null && currGroup != null && prevGroup.id == currGroup.id -> {
                    val prevIds = prevGroup.members.mapTo(HashSet()) { it.id }
                    val currIds = currGroup.members.mapTo(HashSet()) { it.id }
                    for (member in currGroup.members) {
                        if (member.id !in prevIds && member.id != currentUserId) {
                            newEvents += PersistedNotification(
                                id = "group_member_joined_${currGroup.id}_${member.id}_${member.joinedAt}",
                                kind = PersistedNotificationKind.GROUP_MEMBER_JOINED,
                                timestamp = member.joinedAt.takeIf { it > 0L } ?: now,
                                titleArg = member.name,
                                secondaryArg = currGroup.name,
                            )
                        }
                    }
                    for (member in prevGroup.members) {
                        if (member.id !in currIds && member.id != currentUserId) {
                            newEvents += PersistedNotification(
                                id = "group_member_left_${currGroup.id}_${member.id}_$now",
                                kind = PersistedNotificationKind.GROUP_MEMBER_LEFT,
                                timestamp = now,
                                titleArg = member.name,
                                secondaryArg = currGroup.name,
                            )
                        }
                    }
                    if (prevGroup.adminId != currentUserId && currGroup.adminId == currentUserId) {
                        newEvents += PersistedNotification(
                            id = "group_admin_${currGroup.id}_$now",
                            kind = PersistedNotificationKind.GROUP_BECAME_ADMIN,
                            timestamp = now,
                            titleArg = currGroup.name,
                        )
                    }
                }
            }
        }
        nextGroup = currGroup
    }

    if (input.received is RemoteState.Known) {
        for (share in input.received.value) {
            val unusedCount = share.vouchers.count { !it.used }
            if (unusedCount > 0) {
                newEvents += PersistedNotification(
                    id = "received_share_${share.id}",
                    kind = PersistedNotificationKind.RECEIVED_VOUCHER,
                    timestamp = share.createdAt.takeIf { it > 0L } ?: now,
                    titleArg = share.fromName,
                    countArg = unusedCount,
                )
            }
        }
    }

    var nextInitReports = previous.initializedReports
    var nextReports = previous.reports
    if (input.reports is RemoteState.Known) {
        val currentReports = input.reports.value
        if (!previous.initializedReports) {
            nextInitReports = true
        } else {
            val prevById = previous.reports.associateBy { it.id }
            for (report in currentReports) {
                val prev = prevById[report.id]
                val cleanReply = report.reply?.trim()?.takeIf { it.isNotEmpty() }
                val replyHash = cleanReply?.hashCode()
                if (prev == null) {
                    if (report.status != ReportStatus.SENT) {
                        newEvents += PersistedNotification(
                            id = "report_status_${report.id}_${report.status.api}",
                            kind = PersistedNotificationKind.REPORT_STATUS_CHANGED,
                            timestamp = now,
                            titleArg = report.type.api,
                            secondaryArg = report.status.api,
                        )
                    }
                    if (cleanReply != null) {
                        newEvents += PersistedNotification(
                            id = "report_reply_${report.id}_$replyHash",
                            kind = PersistedNotificationKind.REPORT_REPLY,
                            timestamp = now,
                            titleArg = report.type.api,
                            secondaryArg = cleanReply.take(160),
                            tertiaryArg = report.status.api,
                        )
                    }
                } else {
                    if (report.status.api != prev.statusApi) {
                        newEvents += PersistedNotification(
                            id = "report_status_${report.id}_${report.status.api}",
                            kind = PersistedNotificationKind.REPORT_STATUS_CHANGED,
                            timestamp = now,
                            titleArg = report.type.api,
                            secondaryArg = report.status.api,
                        )
                    }
                    if (cleanReply != null && replyHash != prev.replyHash) {
                        newEvents += PersistedNotification(
                            id = "report_reply_${report.id}_$replyHash",
                            kind = PersistedNotificationKind.REPORT_REPLY,
                            timestamp = now,
                            titleArg = report.type.api,
                            secondaryArg = cleanReply.take(160),
                            tertiaryArg = report.status.api,
                        )
                    }
                }
            }
        }
        nextReports = currentReports.map { it.toSnapshot() }
    }

    val mergedHistory = (previous.history + newEvents)
        .distinctBy { it.id }
        .sortedByDescending { it.timestamp }
        .take(maxHistory)

    val updatedTimestamps = mergeLiveTimestamps(
        existing = previous.firstSeenTimestamps,
        activeLiveIds = input.activeLiveIds,
        now = now,
    )

    return previous.copy(
        initializedFriends = nextInitFriends,
        friends = nextFriends,
        initializedGroup = nextInitGroup,
        group = nextGroup,
        initializedReports = nextInitReports,
        reports = nextReports,
        history = mergedHistory,
        firstSeenTimestamps = updatedTimestamps,
    )
}

/** Zapisuje czas pierwszego pojawienia się aktywnych powiadomień wyliczanych na żywo. */
fun mergeLiveTimestamps(
    existing: Map<String, Long>,
    activeLiveIds: Set<String>,
    now: Long,
    maxEntries: Int = MAX_LIVE_TIMESTAMPS,
): Map<String, Long> {
    if (activeLiveIds.isEmpty()) return existing
    val result = LinkedHashMap<String, Long>(existing.size + activeLiveIds.size)
    // Najpierw zatrzymaj już znane aktywne, potem dopisz nowe, na końcu starsze wpisy do limitu.
    for ((id, ts) in existing) {
        if (id in activeLiveIds) result[id] = ts
    }
    for (id in activeLiveIds) {
        if (id !in result) result[id] = now
    }
    for ((id, ts) in existing) {
        if (result.size >= maxEntries) break
        if (id !in result) result[id] = ts
    }
    return result
}

/**
 * Czysta funkcja budująca końcową listę powiadomień do wyświetlenia z połączonych źródeł
 * (aktywne zaproszenia, kończące się bony, aktualizacja, niekompletny profil + historia).
 */
fun buildNotificationList(
    persisted: PersistedNotificationState,
    invites: List<ReceivedInviteDto>,
    walletVouchers: List<Voucher>,
    networks: List<Network>,
    availableUpdate: AppRelease?,
    currentVersionCode: Int,
    user: User?,
    today: LocalDate,
    maxEntries: Int = MAX_NOTIFICATION_HISTORY,
): List<AppNotification> {
    val readSet = persisted.readIds.toHashSet()
    val networkMap = networks.associateBy { it.id }

    val pendingInvites = invites
        .map { invite ->
            val id = inviteNotificationId(invite.id)
            AppNotification.PendingInvite(
                id = id,
                timestamp = invite.utworzono.takeIf { it > 0L } ?: persisted.firstSeenTimestamps[id] ?: 0L,
                unread = id !in readSet,
                inviteId = invite.id,
                inviteType = invite.typ,
                senderName = invite.od.imie,
                groupName = invite.grupa,
            )
        }
        .sortedByDescending { it.timestamp }

    val otherNotifications = mutableListOf<AppNotification>()

    if (user != null && !user.profileComplete) {
        otherNotifications += AppNotification.IncompleteProfile(
            id = INCOMPLETE_PROFILE_NOTIFICATION_ID,
            timestamp = persisted.firstSeenTimestamps[INCOMPLETE_PROFILE_NOTIFICATION_ID]
                ?: user.createdAt.takeIf { it > 0L }
                ?: 0L,
            unread = INCOMPLETE_PROFILE_NOTIFICATION_ID !in readSet,
        )
    }

    if (availableUpdate != null && availableUpdate.code > currentVersionCode) {
        val id = updateNotificationId(availableUpdate.code)
        otherNotifications += AppNotification.AppUpdateAvailable(
            id = id,
            timestamp = persisted.firstSeenTimestamps[id] ?: 0L,
            unread = id !in readSet,
            versionCode = availableUpdate.code,
            versionName = availableUpdate.name,
            critical = availableUpdate.critical,
        )
    }

    for (voucher in walletVouchers) {
        if (voucher.used || voucher.deleted) continue
        val expiry = voucher.expiry?.trim().takeIf { !it.isNullOrEmpty() } ?: continue
        if (Dates.calculateStatus(voucher.used, expiry, today) != VoucherStatus.EXPIRING) continue

        val id = expiringVoucherNotificationId(voucher.id, expiry)
        val networkName = voucher.networkId?.let { networkMap[it]?.name }
            ?: voucher.networkId?.replaceFirstChar { it.uppercase() }
        val daysLeft = Dates.daysUntil(expiry, today)
        val ts = persisted.firstSeenTimestamps[id]
            ?: voucher.modifiedAt.takeIf { it > 0L }
            ?: voucher.createdAt.takeIf { it > 0L }
            ?: 0L
        otherNotifications += AppNotification.VoucherExpiring(
            id = id,
            timestamp = ts,
            unread = id !in readSet,
            voucherId = voucher.id,
            networkName = networkName,
            amountGr = voucher.amountGr,
            expiry = expiry,
            daysUntilExpiry = daysLeft,
        )
    }

    for (item in persisted.history) {
        val unread = item.id !in readSet
        otherNotifications += when (item.kind) {
            PersistedNotificationKind.RECEIVED_VOUCHER -> AppNotification.ReceivedVoucher(
                id = item.id,
                timestamp = item.timestamp,
                unread = unread,
                senderName = item.titleArg,
                voucherCount = item.countArg.coerceAtLeast(1),
            )
            PersistedNotificationKind.NEW_FRIEND -> AppNotification.NewFriend(
                id = item.id,
                timestamp = item.timestamp,
                unread = unread,
                friendName = item.titleArg,
            )
            PersistedNotificationKind.GROUP_MEMBER_JOINED -> AppNotification.GroupMemberJoined(
                id = item.id,
                timestamp = item.timestamp,
                unread = unread,
                memberName = item.titleArg,
                groupName = item.secondaryArg,
            )
            PersistedNotificationKind.GROUP_MEMBER_LEFT -> AppNotification.GroupMemberLeft(
                id = item.id,
                timestamp = item.timestamp,
                unread = unread,
                memberName = item.titleArg,
                groupName = item.secondaryArg,
            )
            PersistedNotificationKind.GROUP_REMOVED_ME -> AppNotification.RemovedFromGroup(
                id = item.id,
                timestamp = item.timestamp,
                unread = unread,
                groupName = item.titleArg,
            )
            PersistedNotificationKind.GROUP_BECAME_ADMIN -> AppNotification.BecameGroupAdmin(
                id = item.id,
                timestamp = item.timestamp,
                unread = unread,
                groupName = item.titleArg,
            )
            PersistedNotificationKind.REPORT_STATUS_CHANGED -> AppNotification.ReportStatusChanged(
                id = item.id,
                timestamp = item.timestamp,
                unread = unread,
                reportType = ReportType.fromApi(item.titleArg),
                status = ReportStatus.fromApi(item.secondaryArg),
            )
            PersistedNotificationKind.REPORT_REPLY -> AppNotification.ReportReply(
                id = item.id,
                timestamp = item.timestamp,
                unread = unread,
                reportType = ReportType.fromApi(item.titleArg),
                replyPreview = item.secondaryArg,
                status = ReportStatus.fromApi(item.tertiaryArg),
            )
        }
    }

    val sortedOthers = otherNotifications
        .distinctBy { it.id }
        .sortedByDescending { it.timestamp }

    return (pendingInvites + sortedOthers)
        .distinctBy { it.id }
        .take(maxEntries)
}

fun inviteNotificationId(inviteId: String): String = "invite_$inviteId"

fun updateNotificationId(versionCode: Int): String = "app_update_$versionCode"

fun expiringVoucherNotificationId(voucherId: String, expiry: String): String =
    "voucher_expiring_${voucherId}_$expiry"

private fun Group.toSnapshot(): GroupSnapshot = GroupSnapshot(
    id = id,
    name = name,
    adminId = adminId,
    members = members.map { it.toSnapshot() },
)

private fun GroupMember.toSnapshot(): GroupMemberSnapshot = GroupMemberSnapshot(
    id = id,
    name = "$firstName $lastName".trim().ifEmpty { "?" },
    joinedAt = joinedAt,
)

private fun Report.toSnapshot(): ReportSnapshot = ReportSnapshot(
    id = id,
    statusApi = status.api,
    replyHash = reply?.trim()?.takeIf { it.isNotEmpty() }?.hashCode(),
)
