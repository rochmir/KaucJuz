package pl.kaucjuz.app.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Voucher(
    val id: String,
    val networkId: String? = null,
    val amountGr: Int? = null,
    val expiry: String? = null, // RRRR-MM-DD
    val issueDate: String? = null,
    val code: String? = null,
    val codeType: String? = null,
    val address: String? = null,
    val used: Boolean = false,
    val usedAt: Long? = null,
    val deleted: Boolean = false,
    val modifiedAt: Long = 0L,
    val serverVersion: Long = 0L,
    val dirty: Boolean = false,
    val createdAt: Long = 0L,
    // komunikat serwera, gdy bon został odrzucony przy synchronizacji; null = brak błędu
    val syncError: String? = null,
    // bon widoczny dla członków grupy właściciela
    val family: Boolean = false,
    val ownerId: String? = null,
    val ownerName: String? = null,
    // id bonu oryginalnego, gdy to kopia powiązana z linku
    val sourceId: String? = null,
    // true, gdy bon należy do zalogowanego użytkownika (ustawiane przez repozytorium)
    val isOwn: Boolean = true,
    val status: VoucherStatus = calculateStatus(used, expiry),
    // liczba opakowań na bonie (rozłączne liczniki); otherPackages = bon bez podziału na puszki i butelki
    val cans: Int? = null,
    val bottles: Int? = null,
    val otherPackages: Int? = null,
    // ważny tylko w placówce wydania; null = stary bon, decyduje ustawienie sieci
    val storeOnly: Boolean? = null
) {
    val codeKind: CodeKind get() = CodeKind.fromApi(codeType)

    companion object {
        fun calculateStatus(
            used: Boolean,
            expiry: String?,
            today: LocalDate = LocalDate.now()
        ): VoucherStatus {
            if (used) return VoucherStatus.USED
            if (expiry.isNullOrBlank()) return VoucherStatus.ACTIVE
            val expiryDate = try {
                LocalDate.parse(expiry.trim())
            } catch (_: Exception) {
                return VoucherStatus.EXPIRED
            }
            val days = ChronoUnit.DAYS.between(today, expiryDate)
            return when {
                days < 0 -> VoucherStatus.EXPIRED
                days <= 7 -> VoucherStatus.EXPIRING
                else -> VoucherStatus.ACTIVE
            }
        }
    }
}
