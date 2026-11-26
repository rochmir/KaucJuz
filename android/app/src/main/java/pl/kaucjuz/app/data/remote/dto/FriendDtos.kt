package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class FriendDto(
    val id: String,
    val imie: String = "",
    val od: Long = 0L,
    val ostatnioWyslano: Long? = null
)

/** Skrócona osoba (np. nadawca/odbiorca udostępnienia). */
@Serializable
data class PersonDto(
    val id: String,
    val imie: String = ""
)

@Serializable
data class FriendsResponseDto(
    val ok: Boolean = true,
    val znajomi: List<FriendDto> = emptyList(),
    val zaproszenie: GroupInviteDto? = null
)

@Serializable
data class FriendPreviewResponseDto(
    val ok: Boolean = true,
    val imie: String = ""
)

@Serializable
data class AddFriendRequest(val kod: String)

@Serializable
data class AddFriendResponseDto(
    val ok: Boolean = true,
    val znajomy: FriendDto? = null
)

@Serializable
data class ReceivedVoucherDto(
    val id: String,
    val siec: String? = null,
    val kwotaGr: Int? = null,
    val termin: String? = null,
    val uzyty: Boolean = false
)

@Serializable
data class ReceivedShareDto(
    val id: String,
    val token: String,
    val od: PersonDto,
    val bony: List<ReceivedVoucherDto> = emptyList(),
    val utworzono: Long = 0L,
    val wygasa: Long = 0L
)

@Serializable
data class ReceivedSharesResponseDto(
    val ok: Boolean = true,
    val odebrane: List<ReceivedShareDto> = emptyList()
)
