package pl.kaucjuz.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.kaucjuz.app.data.notifications.AppNotification
import pl.kaucjuz.app.data.notifications.INCOMPLETE_PROFILE_NOTIFICATION_ID
import pl.kaucjuz.app.data.notifications.NotificationDiffInput
import pl.kaucjuz.app.data.notifications.PersistedNotification
import pl.kaucjuz.app.data.notifications.PersistedNotificationKind
import pl.kaucjuz.app.data.notifications.PersistedNotificationState
import pl.kaucjuz.app.data.notifications.RemoteState
import pl.kaucjuz.app.data.notifications.applyNotificationDiff
import pl.kaucjuz.app.data.notifications.buildNotificationList
import pl.kaucjuz.app.data.notifications.expiringVoucherNotificationId
import pl.kaucjuz.app.data.notifications.inviteNotificationId
import pl.kaucjuz.app.data.notifications.updateNotificationId
import pl.kaucjuz.app.data.remote.dto.InvitePersonDto
import pl.kaucjuz.app.data.remote.dto.ReceivedInviteDto
import pl.kaucjuz.app.data.repository.INVITE_FRIEND
import pl.kaucjuz.app.data.repository.INVITE_GROUP
import pl.kaucjuz.app.data.repository.Report
import pl.kaucjuz.app.data.repository.ReportStatus
import pl.kaucjuz.app.data.repository.ReportType
import pl.kaucjuz.app.data.update.AppRelease
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.Gender
import pl.kaucjuz.app.domain.model.Group
import pl.kaucjuz.app.domain.model.GroupMember
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.ReceivedShare
import pl.kaucjuz.app.domain.model.ReceivedVoucher
import pl.kaucjuz.app.domain.model.User
import pl.kaucjuz.app.domain.model.UserProfile
import pl.kaucjuz.app.domain.model.Voucher
import java.time.LocalDate

class NotificationsTest {

    private val me = "user_me"
    private val today = LocalDate.of(2026, 12, 3)

    private fun member(id: String, first: String, last: String, admin: Boolean = false, joinedAt: Long = 100L) =
        GroupMember(id = id, firstName = first, lastName = last, isAdmin = admin, joinedAt = joinedAt)

    private fun group(
        id: String = "g1",
        name: String = "Rodzina",
        adminId: String = "u2",
        members: List<GroupMember> = listOf(member(me, "Jan", "K"), member("u2", "Anna", "N", admin = true)),
    ) = Group(id = id, name = name, adminId = adminId, createdAt = 10L, members = members, invite = null)

    @Test
    fun firstRun_recordsBaselineWithoutReportingExistingAsNew() {
        val initial = PersistedNotificationState()
        val input = NotificationDiffInput(
            friends = RemoteState.Known(listOf(Friend("f1", "Anna K.", since = 100L, lastSentAt = null))),
            group = RemoteState.Known(group()),
            reports = RemoteState.Known(
                listOf(Report("r1", ReportType.BUG, "Opis", ReportStatus.DONE, reply = "Naprawione", createdAt = 50L)),
            ),
        )

        val next = applyNotificationDiff(me, initial, input, now = 1_000L)

        assertTrue(next.initializedFriends)
        assertTrue(next.initializedGroup)
        assertTrue(next.initializedReports)
        assertEquals(1, next.friends.size)
        assertEquals("g1", next.group?.id)
        assertEquals(1, next.reports.size)
        assertTrue(next.history.isEmpty())
    }

    @Test
    fun networkError_doesNotResetBaselineOrEmitFalseRemovals() {
        val baseline = applyNotificationDiff(
            currentUserId = me,
            previous = PersistedNotificationState(),
            input = NotificationDiffInput(
                friends = RemoteState.Known(listOf(Friend("f1", "Anna", since = 10L, lastSentAt = null))),
                group = RemoteState.Known(group()),
                reports = RemoteState.Known(listOf(Report("r1", ReportType.IDEA, "X", ReportStatus.SENT, null, 1L))),
            ),
            now = 100L,
        )

        val afterError = applyNotificationDiff(
            currentUserId = me,
            previous = baseline,
            input = NotificationDiffInput(
                friends = RemoteState.Unknown,
                group = RemoteState.Unknown,
                received = RemoteState.Unknown,
                reports = RemoteState.Unknown,
            ),
            now = 200L,
        )

        assertEquals(baseline, afterError)
        assertTrue(afterError.history.isEmpty())
    }

    @Test
    fun uninitializedWithNetworkError_staysUninitialized() {
        val next = applyNotificationDiff(
            currentUserId = me,
            previous = PersistedNotificationState(),
            input = NotificationDiffInput(
                friends = RemoteState.Unknown,
                group = RemoteState.Unknown,
                reports = RemoteState.Unknown,
            ),
            now = 100L,
        )

        assertFalse(next.initializedFriends)
        assertFalse(next.initializedGroup)
        assertFalse(next.initializedReports)
        assertNull(next.group)
    }

    @Test
    fun newFriend_emitsOnceWithoutDuplicates() {
        val s0 = applyNotificationDiff(
            me,
            PersistedNotificationState(),
            NotificationDiffInput(friends = RemoteState.Known(listOf(Friend("f1", "Anna", 10L, null)))),
            now = 100L,
        )
        val friends2 = listOf(
            Friend("f1", "Anna", 10L, null),
            Friend("f2", "Piotr", 250L, null),
        )
        val s1 = applyNotificationDiff(me, s0, NotificationDiffInput(friends = RemoteState.Known(friends2)), now = 300L)
        val s2 = applyNotificationDiff(me, s1, NotificationDiffInput(friends = RemoteState.Known(friends2)), now = 400L)

        assertEquals(1, s1.history.size)
        assertEquals(PersistedNotificationKind.NEW_FRIEND, s1.history.single().kind)
        assertEquals("Piotr", s1.history.single().titleArg)
        assertEquals("friend_added_f2_250", s1.history.single().id)
        assertEquals(1, s2.history.size)
    }

    @Test
    fun groupChanges_memberJoinedLeftBecameAdminAndRemovedFromGroup() {
        val mMe = member(me, "Jan", "K", admin = false)
        val mAnna = member("u2", "Anna", "N", admin = true)
        val mKasia = member("u3", "Kasia", "W", admin = false, joinedAt = 500L)

        val s0 = applyNotificationDiff(
            me,
            PersistedNotificationState(),
            NotificationDiffInput(group = RemoteState.Known(group(adminId = "u2", members = listOf(mMe, mAnna)))),
            now = 100L,
        )

        // Dołącza Kasia + zostaję administratorem
        val s1 = applyNotificationDiff(
            me,
            s0,
            NotificationDiffInput(
                group = RemoteState.Known(
                    group(
                        adminId = me,
                        members = listOf(mMe.copy(isAdmin = true), mAnna.copy(isAdmin = false), mKasia),
                    ),
                ),
            ),
            now = 600L,
        )
        assertEquals(
            setOf(PersistedNotificationKind.GROUP_MEMBER_JOINED, PersistedNotificationKind.GROUP_BECAME_ADMIN),
            s1.history.map { it.kind }.toSet(),
        )

        // Odchodzi Anna
        val s2 = applyNotificationDiff(
            me,
            s1,
            NotificationDiffInput(group = RemoteState.Known(group(adminId = me, members = listOf(mMe.copy(isAdmin = true), mKasia)))),
            now = 700L,
        )
        assertTrue(s2.history.any { it.kind == PersistedNotificationKind.GROUP_MEMBER_LEFT && it.titleArg == "Anna N" })

        // Usunięto mnie (serwer zwraca brak grupy)
        val s3 = applyNotificationDiff(
            me,
            s2,
            NotificationDiffInput(group = RemoteState.Known(null)),
            now = 800L,
        )
        assertTrue(s3.history.any { it.kind == PersistedNotificationKind.GROUP_REMOVED_ME && it.titleArg == "Rodzina" })
        assertNull(s3.group)
    }

    @Test
    fun reports_statusChangeAndReplyGenerateDistinctNonDuplicatingEvents() {
        val r1 = Report("rep1", ReportType.BUG, "Błąd skanera", ReportStatus.SENT, reply = null, createdAt = 10L)
        val s0 = applyNotificationDiff(
            me,
            PersistedNotificationState(),
            NotificationDiffInput(reports = RemoteState.Known(listOf(r1))),
            now = 100L,
        )
        assertTrue(s0.history.isEmpty())

        val r1Accepted = r1.copy(status = ReportStatus.ACCEPTED)
        val s1 = applyNotificationDiff(me, s0, NotificationDiffInput(reports = RemoteState.Known(listOf(r1Accepted))), now = 200L)
        assertEquals(1, s1.history.size)
        assertEquals(PersistedNotificationKind.REPORT_STATUS_CHANGED, s1.history.single().kind)

        val r1Replied = r1Accepted.copy(status = ReportStatus.DONE, reply = "Poprawiono w nowej wersji")
        val s2 = applyNotificationDiff(me, s1, NotificationDiffInput(reports = RemoteState.Known(listOf(r1Replied))), now = 300L)
        val s3 = applyNotificationDiff(me, s2, NotificationDiffInput(reports = RemoteState.Known(listOf(r1Replied))), now = 400L)

        assertEquals(3, s2.history.size)
        assertTrue(s2.history.any { it.kind == PersistedNotificationKind.REPORT_REPLY && it.secondaryArg == "Poprawiono w nowej wersji" })
        assertEquals(s2.history, s3.history)
    }

    @Test
    fun receivedShares_ignoresAllUsedAndDeduplicatesByShareId() {
        val shareUnused = ReceivedShare(
            id = "sh1",
            token = "tok1",
            fromId = "f1",
            fromName = "Anna",
            vouchers = listOf(ReceivedVoucher("v1", "biedronka", 600, "2026-12-20", used = false)),
            createdAt = 500L,
            expiresAt = 999L,
        )
        val shareAllUsed = shareUnused.copy(
            id = "sh2",
            vouchers = listOf(ReceivedVoucher("v2", "lidl", 500, "2026-12-20", used = true)),
        )

        val s1 = applyNotificationDiff(
            me,
            PersistedNotificationState(),
            NotificationDiffInput(received = RemoteState.Known(listOf(shareUnused, shareAllUsed))),
            now = 600L,
        )
        val s2 = applyNotificationDiff(
            me,
            s1,
            NotificationDiffInput(received = RemoteState.Known(listOf(shareUnused))),
            now = 700L,
        )

        assertEquals(1, s1.history.size)
        assertEquals("received_share_sh1", s1.history.single().id)
        assertEquals(1, s2.history.size)
    }

    @Test
    fun historyLimit50_keepsNewestWithoutDuplicates() {
        val friends0 = emptyList<Friend>()
        val s0 = applyNotificationDiff(me, PersistedNotificationState(), NotificationDiffInput(friends = RemoteState.Known(friends0)), now = 1L)
        val manyFriends = (1..60).map { i -> Friend("f$i", "Osoba $i", since = i.toLong(), lastSentAt = null) }

        val s1 = applyNotificationDiff(me, s0, NotificationDiffInput(friends = RemoteState.Known(manyFriends)), now = 100L)

        assertEquals(50, s1.history.size)
        assertEquals("Osoba 60", s1.history.first().titleArg)
        assertEquals("Osoba 11", s1.history.last().titleArg)
    }

    @Test
    fun buildNotificationList_combinesAllLiveAndPersistedSourcesWithReadState() {
        val expiringId = expiringVoucherNotificationId("v_exp", "2026-12-06")
        val updateId = updateNotificationId(8)
        val inviteGroupId = inviteNotificationId("inv1")

        val persisted = PersistedNotificationState(
            history = listOf(
                PersistedNotification(
                    id = "received_share_s1",
                    kind = PersistedNotificationKind.RECEIVED_VOUCHER,
                    timestamp = 400L,
                    titleArg = "Anna",
                    countArg = 2,
                ),
            ),
            readIds = listOf(expiringId),
            firstSeenTimestamps = mapOf(updateId to 500L, expiringId to 450L),
        )

        val invites = listOf(
            ReceivedInviteDto("inv1", INVITE_GROUP, InvitePersonDto("u5", "Marek"), grupa = "Dom", utworzono = 300L),
            ReceivedInviteDto("inv2", INVITE_FRIEND, InvitePersonDto("u6", "Ola"), grupa = null, utworzono = 350L),
        )

        val vouchers = listOf(
            Voucher(id = "v_exp", networkId = "biedronka", amountGr = 1200, expiry = "2026-12-06", code = "SECRET_CODE_123", used = false),
            Voucher(id = "v_active", networkId = "lidl", amountGr = 500, expiry = "2026-12-25", used = false),
            Voucher(id = "v_used", networkId = "lidl", amountGr = 500, expiry = "2026-12-05", used = true),
            Voucher(id = "v_expired", networkId = "lidl", amountGr = 500, expiry = "2026-12-01", used = false),
        )
        val networks = listOf(Network("biedronka", "Biedronka", "B", "#E30613"))
        val release = AppRelease(code = 8, name = "0.6.0", sizeBytes = 1024L, sha256 = "abc", notes = "Nowości", critical = false)
        val user = User(id = me, email = "sekret@example.com", createdAt = 100L, profile = null)

        val list = buildNotificationList(
            persisted = persisted,
            invites = invites,
            walletVouchers = vouchers,
            networks = networks,
            availableUpdate = release,
            currentVersionCode = 7,
            user = user,
            today = today,
        )

        // Zaproszenia na początku (newest first: inv2 then inv1)
        assertTrue(list[0] is AppNotification.PendingInvite)
        assertEquals("inv2", (list[0] as AppNotification.PendingInvite).inviteId)
        assertEquals(inviteGroupId, list[1].id)

        // Kończący się bon jest tylko jeden (v_exp) i ma stan przeczytany = true (unread = false)
        val expiring = list.filterIsInstance<AppNotification.VoucherExpiring>()
        assertEquals(1, expiring.size)
        assertEquals("Biedronka", expiring.single().networkName)
        assertEquals(3L, expiring.single().daysUntilExpiry)
        assertFalse(expiring.single().unread)

        // Aktualizacja i niekompletny profil obecne
        assertTrue(list.any { it is AppNotification.AppUpdateAvailable && it.versionName == "0.6.0" && it.unread })
        assertTrue(list.any { it is AppNotification.IncompleteProfile && it.id == INCOMPLETE_PROFILE_NOTIFICATION_ID && it.unread })

        // Po aktualizacji do wersji 8 i uzupełnieniu profilu oba powiadomienia znikają
        val afterUpgrade = buildNotificationList(
            persisted = persisted,
            invites = emptyList(),
            walletVouchers = vouchers,
            networks = networks,
            availableUpdate = release,
            currentVersionCode = 8,
            user = user.copy(profile = UserProfile("Jan", "Kowalski", Gender.MALE, "1990-01-01")),
            today = today,
        )
        assertFalse(afterUpgrade.any { it is AppNotification.AppUpdateAvailable })
        assertFalse(afterUpgrade.any { it is AppNotification.IncompleteProfile })
    }

    @Test
    fun persistedStateJson_containsNoVoucherCodesOrEmails() {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }
        val state = applyNotificationDiff(
            me,
            PersistedNotificationState(),
            NotificationDiffInput(
                friends = RemoteState.Known(listOf(Friend("f1", "Anna", 10L, null))),
                received = RemoteState.Known(
                    listOf(
                        ReceivedShare(
                            id = "s1",
                            token = "share_tok",
                            fromId = "f1",
                            fromName = "Anna",
                            vouchers = listOf(ReceivedVoucher("v1", "biedronka", 600, "2026-12-20", false)),
                            createdAt = 100L,
                            expiresAt = 200L,
                        ),
                    ),
                ),
            ),
            now = 100L,
        )
        val serialized = json.encodeToString(PersistedNotificationState.serializer(), state)
        assertFalse(serialized.contains("@"))
        assertFalse(serialized.contains("share_tok"))
    }
}
