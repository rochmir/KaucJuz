package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class GroupMemberDto(
    val id: String,
    val imie: String = "",
    val nazwisko: String = "",
    val admin: Boolean = false,
    val dolaczyl: Long = 0L
)

@Serializable
data class GroupInviteDto(
    val kod: String,
    val url: String,
    val wygasa: Long
)

@Serializable
data class GroupDto(
    val id: String,
    val nazwa: String,
    val adminId: String,
    val utworzono: Long = 0L,
    val czlonkowie: List<GroupMemberDto> = emptyList(),
    val zaproszenie: GroupInviteDto? = null
)

@Serializable
data class GroupResponseDto(
    val ok: Boolean = true,
    val grupa: GroupDto? = null
)

@Serializable
data class GroupNameRequest(val nazwa: String)

@Serializable
data class InviteResponseDto(
    val ok: Boolean = true,
    val zaproszenie: GroupInviteDto? = null
)

@Serializable
data class JoinGroupRequest(val kod: String)

@Serializable
data class TransferAdminRequest(val id: String)

@Serializable
data class GroupPreviewResponseDto(
    val ok: Boolean = true,
    val nazwa: String = "",
    val liczbaCzlonkow: Int = 0,
    val admin: String = "",
    val pelna: Boolean = false
)
