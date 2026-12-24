package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class OwnerDto(
    val id: String,
    val imie: String? = null
)

@Serializable
data class VoucherDto(
    val id: String,
    // stuby usunięcia ({id, usuniety, wersja}) nie mają pozostałych pól
    val siec: String? = null,
    val kwotaGr: Int? = null,
    val termin: String? = null,
    val dataWydania: String? = null,
    val kod: String? = null,
    val typKodu: String? = null,
    val adres: String? = null,
    val uzyty: Boolean = false,
    val uzytyKiedy: Long? = null,
    val usuniety: Boolean = false,
    val zmieniono: Long = 0L,
    val wersja: Long? = null,
    val rodzinny: Boolean = false,
    val wlasciciel: OwnerDto? = null,
    val zrodloId: String? = null,
    val puszki: Int? = null,
    val butelki: Int? = null,
    val opakowaniaInne: Int? = null,
    val tylkoPlacowka: Boolean? = null
)

@Serializable
data class SyncVoucherItemDto(
    val id: String,
    val siec: String? = null,
    val kwotaGr: Int? = null,
    val termin: String? = null,
    val dataWydania: String? = null,
    val kod: String? = null,
    val typKodu: String? = null,
    val adres: String? = null,
    val uzyty: Boolean = false,
    val uzytyKiedy: Long? = null,
    val usuniety: Boolean = false,
    val zmieniono: Long,
    val rodzinny: Boolean = false,
    val przywroc: Boolean? = null,
    // JsonPrimitive zamiast Int?/Boolean?: przy explicitNulls = false tylko tak da się wysłać jawny null (JsonNull)
    val puszki: JsonPrimitive? = null,
    val butelki: JsonPrimitive? = null,
    val opakowaniaInne: JsonPrimitive? = null,
    val tylkoPlacowka: JsonPrimitive? = null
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
    val wersja: Long = 0L,
    val grupaId: String? = null
)

@Serializable
data class VouchersResponseDto(
    val ok: Boolean = true,
    val bony: List<VoucherDto> = emptyList(),
    val wersja: Long = 0L,
    val grupaId: String? = null
)
