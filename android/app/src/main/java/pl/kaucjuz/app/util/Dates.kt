package pl.kaucjuz.app.util

import pl.kaucjuz.app.domain.model.VoucherStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object Dates {
    private val ISO_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE // RRRR-MM-DD
    private val DISPLAY_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /**
     * Formatuje datę ISO ("2026-12-31") do formatu wyświetlania "31.12.2026".
     */
    fun formatDisplayDate(isoDate: String?): String {
        if (isoDate.isNullOrBlank()) return ""
        return try {
            val date = LocalDate.parse(isoDate.trim(), ISO_FORMATTER)
            date.format(DISPLAY_FORMATTER)
        } catch (_: Exception) {
            isoDate
        }
    }

    /**
     * Zwraca liczbę dni do terminu ważności bonu względem zadanej daty (domyślnie dzisiaj).
     * Wartość ujemna oznacza przeterminowanie.
     * Zwraca null w przypadku niepoprawnego formatu daty.
     */
    fun daysUntil(expiryIso: String, today: LocalDate = LocalDate.now()): Long? {
        return try {
            val expiryDate = LocalDate.parse(expiryIso.trim(), ISO_FORMATTER)
            ChronoUnit.DAYS.between(today, expiryDate)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Oblicza status bonu:
     * - used -> USED
     * - brak terminu (null/pusty) -> ACTIVE
     * - dni do terminu < 0 -> EXPIRED
     * - dni do terminu <= 7 -> EXPIRING
     * - w pozostałych przypadkach -> ACTIVE
     */
    fun calculateStatus(
        used: Boolean,
        expiryIso: String?,
        today: LocalDate = LocalDate.now()
    ): VoucherStatus {
        if (used) return VoucherStatus.USED
        if (expiryIso.isNullOrBlank()) return VoucherStatus.ACTIVE
        val days = daysUntil(expiryIso, today) ?: return VoucherStatus.EXPIRED
        return when {
            days < 0 -> VoucherStatus.EXPIRED
            days <= 7 -> VoucherStatus.EXPIRING
            else -> VoucherStatus.ACTIVE
        }
    }
}

/** Formatuje datę ISO na "dd.MM.yyyy" (np. "31.12.2026"). */
fun formatDisplayDate(isoDate: String?): String = Dates.formatDisplayDate(isoDate)

/** Oblicza liczbę dni do terminu ważności bonu względem podanej daty. */
fun daysUntil(expiryIso: String, today: LocalDate = LocalDate.now()): Long? = Dates.daysUntil(expiryIso, today)

/** Oblicza status bonu według reguł (USED, EXPIRED, EXPIRING, ACTIVE). */
fun calculateVoucherStatus(
    used: Boolean,
    expiryIso: String?,
    today: LocalDate = LocalDate.now()
): VoucherStatus = Dates.calculateStatus(used, expiryIso, today)
