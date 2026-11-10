package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class NetworkDto(
    val id: String,
    val nazwa: String,
    val litera: String,
    val kolor: String,
    val tylkoPlacowka: Boolean = false,
    val aktywna: Boolean = true,
    val kolejnosc: Int? = null
)

@Serializable
data class NetworksResponseDto(
    val ok: Boolean = true,
    val wersja: Long? = null,
    val sieci: List<NetworkDto> = emptyList()
)
