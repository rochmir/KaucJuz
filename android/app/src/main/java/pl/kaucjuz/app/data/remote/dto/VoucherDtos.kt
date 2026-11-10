package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class VoucherDto(
    val id: String,
    val siec: String,
    val kwotaGr: Int,
    val termin: String,
    val dataWydania: String? = null,
    val kod: String? = null,
    val typKodu: String? = null,
    val adres: String? = null,
    val uzyty: Boolean = false,
    val uzytyKiedy: Long? = null,
    val usuniety: Boolean = false,
    val zmieniono: Long,
    val wersja: Long? = null
)

@Serializable
data class SyncVoucherItemDto(
    val id: String,
    val siec: String,
    val kwotaGr: Int,
    val termin: String,
    val dataWydania: String? = null,
    val kod: String? = null,
    val typKodu: String? = null,
    val adres: String? = null,
    val uzyty: Boolean = false,
    val uzytyKiedy: Long? = null,
    val usuniety: Boolean = false,
    val zmieniono: Long,
    val przywroc: Boolean? = null
)

@Serializable
data class SyncVouchersRequest(
    val bony: List<SyncVoucherItemDto>
)

@Serializable
data class SyncVouchersResponseDto(
    val ok: Boolean = true,
    val bony: List<VoucherDto> = emptyList(),
    val odrzucone: List<String> = emptyList(),
    val wersja: Long = 0L
)

@Serializable
data class VouchersResponseDto(
    val ok: Boolean = true,
    val bony: List<VoucherDto> = emptyList(),
    val wersja: Long = 0L
)
