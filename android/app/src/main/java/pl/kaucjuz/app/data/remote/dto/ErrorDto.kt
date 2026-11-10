package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ErrorDto(
    val ok: Boolean = false,
    val kod: String? = null,
    val blad: String? = null
)
