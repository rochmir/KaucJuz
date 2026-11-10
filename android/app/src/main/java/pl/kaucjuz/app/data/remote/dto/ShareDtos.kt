package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ShareDto(
    val id: String,
    val url: String,
    val bony: List<String> = emptyList(),
    val utworzono: Long,
    val wygasa: Long,
    val uniewazniono: Boolean = false
)

@Serializable
data class CreateShareRequest(
    val bony: List<String>,
    val dni: Int
)

@Serializable
data class CreateShareResponseDto(
    val ok: Boolean = true,
    val udostepnienie: ShareDto? = null
)

@Serializable
data class SharesResponseDto(
    val ok: Boolean = true,
    val udostepnienia: List<ShareDto> = emptyList()
)
