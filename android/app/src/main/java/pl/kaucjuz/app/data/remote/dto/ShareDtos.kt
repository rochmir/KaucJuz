package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ShareDto(
    val id: String,
    val url: String? = null,
    val bony: List<String> = emptyList(),
    val utworzono: Long,
    val wygasa: Long,
    val uniewazniono: Boolean = false,
    val dla: PersonDto? = null
)

@Serializable
data class CreateShareRequest(
    val bony: List<String>,
    val dni: Int,
    val dla: String? = null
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

@Serializable
data class AddSharedVoucherRequest(
    val token: String,
    val bonId: String,
    val id: String,
    val rodzinny: Boolean = false
)

@Serializable
data class AddSharedVoucherResponseDto(
    val ok: Boolean = true,
    val bon: VoucherDto? = null
)

@Serializable
data class PublicNetworkDto(
    val id: String,
    val nazwa: String = "",
    val litera: String = "",
    val kolor: String = ""
)

@Serializable
data class PublicVoucherDto(
    val id: String,
    val siec: PublicNetworkDto? = null,
    val kwotaGr: Int? = null,
    val termin: String? = null,
    val kod: String? = null,
    val typKodu: String? = null,
    val adres: String? = null,
    val uzyty: Boolean = false,
    val uzytyKiedy: Long? = null
)

@Serializable
data class PublicShareResponseDto(
    val ok: Boolean = true,
    val wygasa: Long = 0L,
    val bony: List<PublicVoucherDto> = emptyList()
)
