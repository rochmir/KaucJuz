package pl.kaucjuz.app.domain.model

/** Status bonu pokazywany w pigułce (aktywny, kończy się, przeterminowany, wykorzystany). */
enum class VoucherStatus { ACTIVE, EXPIRING, EXPIRED, USED }

/**
 * Reguła archiwum (jedno miejsce): bon wykorzystany znika z portfela po [HOLD_MS] od `usedAt`
 * i trafia do archiwum w Ustawieniach. W tym czasie można go jeszcze cofnąć w portfelu.
 */
object VoucherArchive {
    const val HOLD_MS: Long = 60L * 60L * 1000L

    fun isArchived(used: Boolean, usedAt: Long?, now: Long): Boolean =
        used && usedAt != null && now - usedAt >= HOLD_MS

    /** Ile milisekund zostało do przeniesienia do archiwum (0 = już w archiwum, null = nie dotyczy). */
    fun remainingMs(used: Boolean, usedAt: Long?, now: Long): Long? {
        if (!used || usedAt == null) return null
        return (HOLD_MS - (now - usedAt)).coerceAtLeast(0L)
    }
}

fun Voucher.isArchived(now: Long = System.currentTimeMillis()): Boolean =
    VoucherArchive.isArchived(used, usedAt, now)
