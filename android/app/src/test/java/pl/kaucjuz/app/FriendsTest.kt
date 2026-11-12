package pl.kaucjuz.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.kaucjuz.app.data.mapper.sortFriends
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.remote.dto.CreateShareRequest
import pl.kaucjuz.app.data.remote.dto.FriendsResponseDto
import pl.kaucjuz.app.data.remote.dto.ReceivedSharesResponseDto
import pl.kaucjuz.app.data.remote.dto.ShareDto
import pl.kaucjuz.app.data.repository.normalizeFriendCode
import pl.kaucjuz.app.data.repository.recipientsOf
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.ui.navigation.PendingLink
import pl.kaucjuz.app.ui.navigation.parseDeepLinkParts
import pl.kaucjuz.app.ui.screens.share.ShareAction
import pl.kaucjuz.app.ui.screens.share.shareActionFor
import pl.kaucjuz.app.ui.screens.share.toggleFriendSelection

class FriendsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Test
    fun parsesFriendsResponse() {
        val dto = json.decodeFromString<FriendsResponseDto>(
            """{"ok":true,"znajomi":[
              {"id":"a","imie":"Anna K.","od":10,"ostatnioWyslano":50},
              {"id":"b","imie":"Jan","od":20,"ostatnioWyslano":null}],
              "zaproszenie":{"kod":"K7M2PX","url":"https://kaucjuz.pl/z/K7M2PX","wygasa":99}}""",
        )
        val friends = dto.znajomi.map { it.toDomain() }
        assertEquals("Anna K.", friends[0].name)
        assertEquals(50L, friends[0].lastSentAt)
        assertNull(friends[1].lastSentAt)
        assertEquals("K7M2PX", dto.zaproszenie?.kod)
    }

    @Test
    fun parsesNullInvite() {
        val dto = json.decodeFromString<FriendsResponseDto>("""{"ok":true,"znajomi":[],"zaproszenie":null}""")
        assertNull(dto.zaproszenie)
    }

    @Test
    fun parsesReceivedShares() {
        val dto = json.decodeFromString<ReceivedSharesResponseDto>(
            """{"ok":true,"odebrane":[{"id":"s1","token":"tok","od":{"id":"u1","imie":"Anna K."},
              "bony":[{"id":"b1","siec":"biedronka","kwotaGr":600,"termin":"2026-12-31","uzyty":false}],
              "utworzono":1,"wygasa":2}]}""",
        )
        val r = dto.odebrane.single().toDomain()
        assertEquals("Anna K.", r.fromName)
        assertEquals("tok", r.token)
        assertEquals(600, r.vouchers.single().amountGr)
        assertEquals("biedronka", r.vouchers.single().networkId)
    }

    @Test
    fun sortsRecentlySentFirstThenNewest() {
        val list = listOf(
            Friend("old", "A", since = 1, lastSentAt = null),
            Friend("sentEarly", "B", since = 2, lastSentAt = 100),
            Friend("new", "C", since = 9, lastSentAt = null),
            Friend("sentLate", "D", since = 3, lastSentAt = 500),
        )
        assertEquals(listOf("sentLate", "sentEarly", "new", "old"), sortFriends(list).map { it.id })
    }

    @Test
    fun normalizesCode() {
        assertEquals("K7M2PX", normalizeFriendCode(" k7m-2px "))
        assertEquals("K7M2PX", normalizeFriendCode("k7m2pxabc"))
        assertEquals("", normalizeFriendCode("IO01"))
    }

    @Test
    fun togglingSelection() {
        assertEquals("a", toggleFriendSelection(null, "a"))
        assertNull(toggleFriendSelection("a", "a"))
        assertEquals("b", toggleFriendSelection("a", "b"))
    }

    @Test
    fun actionDependsOnSelection() {
        assertEquals(ShareAction.LINK, shareActionFor(null))
        assertEquals(ShareAction.FRIEND, shareActionFor("a"))
    }

    @Test
    fun createShareRequestOmitsDlaWhenNull() {
        val plain = json.encodeToString(CreateShareRequest.serializer(), CreateShareRequest(listOf("x"), 7))
        assertTrue(!plain.contains("dla"))
        val withFriend = json.encodeToString(CreateShareRequest.serializer(), CreateShareRequest(listOf("x"), 7, "f1"))
        assertTrue(withFriend.contains("\"dla\":\"f1\""))
    }

    @Test
    fun shareDtoCarriesRecipient() {
        val shares = json.decodeFromString<List<ShareDto>>(
            """[{"id":"s1","url":"u","bony":["b"],"utworzono":1,"wygasa":2,"dla":{"id":"f1","imie":"Anna K."}},
                {"id":"s2","url":"u","bony":["b"],"utworzono":1,"wygasa":2,"dla":null}]""",
        )
        val map = recipientsOf(shares)
        assertEquals(setOf("s1"), map.keys)
        assertEquals("Anna K.", map["s1"]?.name)
    }

    @Test
    fun deepLinkFriend() {
        val link = parseDeepLinkParts("https", "kaucjuz.pl", listOf("z", "k7m2px"))
        assertEquals(PendingLink.AddFriend("K7M2PX"), link)
        assertNull(parseDeepLinkParts("https", "evil.example", listOf("z", "K7M2PX")))
        assertNull(parseDeepLinkParts("https", "kaucjuz.pl", listOf("z")))
    }
}
