package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    val email: String,
    val haslo: String
)

@Serializable
data class LoginRequest(
    val email: String,
    val haslo: String
)

@Serializable
data class DeleteAccountRequest(
    val haslo: String
)

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    val utworzono: Long
)

@Serializable
data class AuthResponseDto(
    val ok: Boolean = true,
    val token: String? = null,
    val uzytkownik: UserDto? = null
)

@Serializable
data class MeResponseDto(
    val ok: Boolean = true,
    val uzytkownik: UserDto? = null
)

@Serializable
data class BasicResponseDto(
    val ok: Boolean = true
)
