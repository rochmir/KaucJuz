package pl.kaucjuz.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.kaucjuz.app.data.remote.dto.DirectInvitesResponseDto
import pl.kaucjuz.app.data.remote.dto.SentInviteDto
import pl.kaucjuz.app.data.repository.INVITE_FRIEND
import pl.kaucjuz.app.data.repository.INVITE_GROUP
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.Group
import pl.kaucjuz.app.domain.model.GroupMember
import pl.kaucjuz.app.domain.model.stripSymbologyPrefix
import pl.kaucjuz.app.ui.navigation.PendingLink
import pl.kaucjuz.app.ui.navigation.parseDeepLinkParts
import pl.kaucjuz.app.ui.screens.shared.canInviteMemberAsFriend
import pl.kaucjuz.app.ui.screens.shared.invitableFriendsForGroup
import pl.kaucjuz.app.ui.screens.shared.sentInvitesByRecipient
import java.net.URI

class Invites05Test {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Test
    fun invitableFriendsForGroup_excludesExistingMembers() {
        val friends = listOf(
            Friend(id = "u1", name = "Anna", since = 10L, lastSentAt = null),
            Friend(id = "u2", name = "Jan", since = 20L, lastSentAt = null),
            Friend(id = "u3", name = "Ola", since = 30L, lastSentAt = null),
        )
        val group = Group(
            id = "g1",
            name = "Rodzina",
            adminId = "me",
            createdAt = 1L,
            members = listOf(
                GroupMember(id = "me", firstName = "Ja", lastName = "K", isAdmin = true, joinedAt = 1L),
                GroupMember(id = "u2", firstName = "Jan", lastName = "N", isAdmin = false, joinedAt = 2L),
            ),
            invite = null,
        )

        val result = invitableFriendsForGroup(friends, group)
        assertEquals(listOf("u1", "u3"), result.map { it.id })
        assertEquals(listOf("u1", "u2", "u3"), invitableFriendsForGroup(friends, null).map { it.id })
    }

    @Test
    fun sentInvitesByRecipient_filtersByType() {
        val sent = listOf(
            SentInviteDto(id = "i1", typ = INVITE_GROUP, dla = "u1"),
            SentInviteDto(id = "i2", typ = INVITE_FRIEND, dla = "u2"),
            SentInviteDto(id = "i3", typ = INVITE_GROUP, dla = "u3"),
        )

        val groupMap = sentInvitesByRecipient(sent, INVITE_GROUP)
        assertEquals(setOf("u1", "u3"), groupMap.keys)
        assertEquals("i1", groupMap["u1"]?.id)

        val friendMap = sentInvitesByRecipient(sent, INVITE_FRIEND)
        assertEquals(setOf("u2"), friendMap.keys)
        assertEquals("i2", friendMap["u2"]?.id)
    }

    @Test
    fun canInviteMemberAsFriend_checksSelfAndFriends() {
        val friendIds = setOf("u2")
        assertFalse(canInviteMemberAsFriend("me", "me", friendIds))
        assertFalse(canInviteMemberAsFriend("u2", "me", friendIds))
        assertFalse(canInviteMemberAsFriend("u3", null, friendIds))
        assertTrue(canInviteMemberAsFriend("u3", "me", friendIds))
    }

    @Test
    fun parsesDirectInvitesResponse() {
        val dto = json.decodeFromString<DirectInvitesResponseDto>(
            """{"ok":true,
              "odebrane":[{"id":"r1","typ":"grupa","od":{"id":"u1","imie":"Anna K."},"grupa":"Dom","utworzono":100}],
              "wyslane":[{"id":"s1","typ":"znajomy","dla":"u2"}]}""",
        )
        assertEquals(1, dto.odebrane.size)
        assertEquals(INVITE_GROUP, dto.odebrane.single().typ)
        assertEquals("Dom", dto.odebrane.single().grupa)
        assertEquals("s1", dto.wyslane.single().id)
        assertEquals(INVITE_FRIEND, dto.wyslane.single().typ)
        assertEquals("u2", dto.wyslane.single().dla)
    }

    @Test
    fun deepLinkFromQrRawValue_handlesPrefixAndAppRoutes() {
        fun parseRaw(raw: String): PendingLink? {
            val cleaned = stripSymbologyPrefix(raw).trim()
            val uri = runCatching { URI.create(cleaned) }.getOrNull() ?: return null
            val segments = uri.path.orEmpty().trim('/').split('/').filter { it.isNotEmpty() }
            return parseDeepLinkParts(uri.scheme, uri.host, segments)
        }

        assertEquals(
            PendingLink.AddFriend("K7M2PX"),
            parseRaw("]Q3https://kaucjuz.pl/z/k7m2px"),
        )
        assertEquals(
            PendingLink.JoinGroup("AB23CD"),
            parseRaw("  https://kaucjuz.pl/g/ab23cd  "),
        )
        assertEquals(
            PendingLink.AddShared("abcdefghijklmnop", ""),
            parseRaw("https://kaucjuz.pl/dodaj/abcdefghijklmnop"),
        )
        assertEquals(
            PendingLink.AddShared("abcdefghijklmnop", "12345678-1234-1234-1234-1234567890ab"),
            parseRaw("https://www.kaucjuz.pl/dodaj/abcdefghijklmnop/12345678-1234-1234-1234-1234567890ab"),
        )
        assertNull(parseRaw("5901234567890"))
        assertNull(parseRaw("https://example.com/z/K7M2PX"))
    }
}
