package pl.kaucjuz.app.data.mapper

import pl.kaucjuz.app.data.remote.dto.FriendDto
import pl.kaucjuz.app.data.remote.dto.GroupInviteDto
import pl.kaucjuz.app.data.remote.dto.ReceivedShareDto
import pl.kaucjuz.app.data.remote.dto.ReceivedVoucherDto
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.FriendInvite
import pl.kaucjuz.app.domain.model.ReceivedShare
import pl.kaucjuz.app.domain.model.ReceivedVoucher

fun FriendDto.toDomain() = Friend(id = id, name = imie, since = od, lastSentAt = ostatnioWyslano)

fun GroupInviteDto.toFriendInvite() = FriendInvite(code = kod, url = url, expiresAt = wygasa)

fun ReceivedVoucherDto.toDomain() = ReceivedVoucher(
    id = id, networkId = siec, amountGr = kwotaGr, expiry = termin, used = uzyty
)

fun ReceivedShareDto.toDomain() = ReceivedShare(
    id = id,
    token = token,
    fromId = od.id,
    fromName = od.imie,
    vouchers = bony.map { it.toDomain() },
    createdAt = utworzono,
    expiresAt = wygasa
)

/**
 * Kolejność znajomych: ostatnio wysyłani pierwsi (serwer już tak zwraca – to zabezpieczenie),
 * potem po dacie dodania malejąco.
 */
fun sortFriends(friends: List<Friend>): List<Friend> =
    friends.sortedWith(
        compareByDescending<Friend> { it.lastSentAt != null }
            .thenByDescending { it.lastSentAt ?: 0L }
            .thenByDescending { it.since }
    )
