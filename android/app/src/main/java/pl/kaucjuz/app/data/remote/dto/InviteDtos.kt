package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

/** Zaproszenia w aplikacji, kontrakt: docs/api-0.5.md. */
@Serializable
data class InvitePersonDto(val id: String, val imie: String)

@Serializable
data class ReceivedInviteDto(
    val id: String,
    val typ: String,
    val od: InvitePersonDto,
    val grupa: String? = null,
    val utworzono: Long = 0,
)

@Serializable
data class SentInviteDto(val id: String, val typ: String, val dla: String)

@Serializable
data class DirectInvitesResponseDto(
    val ok: Boolean = true,
    val odebrane: List<ReceivedInviteDto> = emptyList(),
    val wyslane: List<SentInviteDto> = emptyList(),
)

@Serializable
data class SendInviteRequest(val typ: String, val dla: String)
