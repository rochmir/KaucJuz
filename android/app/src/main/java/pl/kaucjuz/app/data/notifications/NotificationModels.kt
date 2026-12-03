package pl.kaucjuz.app.data.notifications

import kotlinx.serialization.Serializable
import pl.kaucjuz.app.data.repository.ReportStatus
import pl.kaucjuz.app.data.repository.ReportType

const val MAX_NOTIFICATION_HISTORY = 50
const val MAX_READ_IDS = 200
const val MAX_LIVE_TIMESTAMPS = 100
const val INCOMPLETE_PROFILE_NOTIFICATION_ID = "account_incomplete_profile"

/** Stan zdalnego źródła: odróżnia brak danych/błąd sieci od potwierdzonej pustej odpowiedzi. */
sealed interface RemoteState<out T> {
    data object Unknown : RemoteState<Nothing>
    data class Known<out T>(val value: T) : RemoteState<T>
}

@Serializable
data class FriendSnapshot(
    val id: String,
    val name: String,
)

@Serializable
data class GroupMemberSnapshot(
    val id: String,
    val name: String,
    val joinedAt: Long = 0L,
)

@Serializable
data class GroupSnapshot(
    val id: String,
    val name: String,
    val adminId: String,
    val members: List<GroupMemberSnapshot>,
)

@Serializable
data class ReportSnapshot(
    val id: String,
    val statusApi: String,
    val replyHash: Int? = null,
)

@Serializable
enum class PersistedNotificationKind {
    RECEIVED_VOUCHER,
    NEW_FRIEND,
    GROUP_MEMBER_JOINED,
    GROUP_MEMBER_LEFT,
    GROUP_REMOVED_ME,
    GROUP_BECAME_ADMIN,
    REPORT_STATUS_CHANGED,
    REPORT_REPLY,
}

/**
 * Zapisywany lokalnie wpis historii (bez kodów bonów i bez e-maili).
 */
@Serializable
data class PersistedNotification(
    val id: String,
    val kind: PersistedNotificationKind,
    val timestamp: Long,
    val titleArg: String = "",
    val secondaryArg: String = "",
    val tertiaryArg: String = "",
    val countArg: Int = 0,
)

@Serializable
data class PersistedNotificationState(
    val initializedFriends: Boolean = false,
    val friends: List<FriendSnapshot> = emptyList(),
    val initializedGroup: Boolean = false,
    val group: GroupSnapshot? = null,
    val initializedReports: Boolean = false,
    val reports: List<ReportSnapshot> = emptyList(),
    val history: List<PersistedNotification> = emptyList(),
    val readIds: List<String> = emptyList(),
    val firstSeenTimestamps: Map<String, Long> = emptyMap(),
)

/** Model powiadomienia prezentowany na ekranie centrum powiadomień. */
sealed interface AppNotification {
    val id: String
    val timestamp: Long
    val unread: Boolean

    data class PendingInvite(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val inviteId: String,
        val inviteType: String,
        val senderName: String,
        val groupName: String?,
    ) : AppNotification

    data class ReceivedVoucher(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val senderName: String,
        val voucherCount: Int,
    ) : AppNotification

    data class NewFriend(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val friendName: String,
    ) : AppNotification

    data class GroupMemberJoined(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val memberName: String,
        val groupName: String,
    ) : AppNotification

    data class GroupMemberLeft(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val memberName: String,
        val groupName: String,
    ) : AppNotification

    data class RemovedFromGroup(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val groupName: String,
    ) : AppNotification

    data class BecameGroupAdmin(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val groupName: String,
    ) : AppNotification

    data class AppUpdateAvailable(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val versionCode: Int,
        val versionName: String,
        val critical: Boolean,
    ) : AppNotification

    data class ReportStatusChanged(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val reportType: ReportType,
        val status: ReportStatus,
    ) : AppNotification

    data class ReportReply(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val reportType: ReportType,
        val replyPreview: String,
        val status: ReportStatus,
    ) : AppNotification

    data class VoucherExpiring(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
        val voucherId: String,
        val networkName: String?,
        val amountGr: Int?,
        val expiry: String,
        val daysUntilExpiry: Long?,
    ) : AppNotification

    data class IncompleteProfile(
        override val id: String,
        override val timestamp: Long,
        override val unread: Boolean,
    ) : AppNotification
}
