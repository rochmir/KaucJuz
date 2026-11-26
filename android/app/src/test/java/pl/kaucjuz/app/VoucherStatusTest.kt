package pl.kaucjuz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.domain.model.VoucherStatus
import pl.kaucjuz.app.ui.screens.voucherform.calculateExpiryFromDays
import pl.kaucjuz.app.util.Dates
import pl.kaucjuz.app.util.calculateVoucherStatus
import java.time.LocalDate

class VoucherStatusTest {

    private val today = LocalDate.of(2026, 11, 10)

    @Test
    fun calculateStatus_boundaryMinusOneDayReturnsExpired() {
        // Dni do terminu < 0 -> EXPIRED
        val minusOneDay = today.minusDays(1).toString()
        assertEquals(
            VoucherStatus.EXPIRED,
            calculateVoucherStatus(used = false, expiryIso = minusOneDay, today = today)
        )
        assertEquals(
            VoucherStatus.EXPIRED,
            Voucher.calculateStatus(used = false, expiry = minusOneDay, today = today)
        )
    }

    @Test
    fun calculateStatus_boundaryZeroDaysReturnsExpiring() {
        // Dni do terminu = 0 (dzisiaj) -> EXPIRING (<= 7)
        val zeroDays = today.toString()
        assertEquals(
            VoucherStatus.EXPIRING,
            calculateVoucherStatus(used = false, expiryIso = zeroDays, today = today)
        )
        assertEquals(
            VoucherStatus.EXPIRING,
            Voucher.calculateStatus(used = false, expiry = zeroDays, today = today)
        )
    }

    @Test
    fun calculateStatus_boundarySevenDaysReturnsExpiring() {
        // Dni do terminu = 7 -> EXPIRING (<= 7)
        val sevenDays = today.plusDays(7).toString()
        assertEquals(
            VoucherStatus.EXPIRING,
            calculateVoucherStatus(used = false, expiryIso = sevenDays, today = today)
        )
        assertEquals(
            VoucherStatus.EXPIRING,
            Voucher.calculateStatus(used = false, expiry = sevenDays, today = today)
        )
    }

    @Test
    fun calculateStatus_boundaryEightDaysReturnsActive() {
        // Dni do terminu = 8 -> ACTIVE (inaczej)
        val eightDays = today.plusDays(8).toString()
        assertEquals(
            VoucherStatus.ACTIVE,
            calculateVoucherStatus(used = false, expiryIso = eightDays, today = today)
        )
        assertEquals(
            VoucherStatus.ACTIVE,
            Voucher.calculateStatus(used = false, expiry = eightDays, today = today)
        )
    }

    @Test
    fun calculateStatus_usedTakesPrecedenceOverDates() {
        // used -> USED bez względu na termin
        val past = today.minusDays(1).toString()
        val todayStr = today.toString()
        val inSevenDays = today.plusDays(7).toString()
        val inEightDays = today.plusDays(8).toString()

        assertEquals(
            VoucherStatus.USED,
            calculateVoucherStatus(used = true, expiryIso = past, today = today)
        )
        assertEquals(
            VoucherStatus.USED,
            calculateVoucherStatus(used = true, expiryIso = todayStr, today = today)
        )
        assertEquals(
            VoucherStatus.USED,
            calculateVoucherStatus(used = true, expiryIso = inSevenDays, today = today)
        )
        assertEquals(
            VoucherStatus.USED,
            calculateVoucherStatus(used = true, expiryIso = inEightDays, today = today)
        )
    }

    @Test
    fun dates_formatDisplayDate() {
        assertEquals("31.12.2026", Dates.formatDisplayDate("2026-12-31"))
        assertEquals("10.11.2026", Dates.formatDisplayDate("2026-11-10"))
        assertEquals("", Dates.formatDisplayDate(null))
        assertEquals("", Dates.formatDisplayDate("   "))
    }

    @Test
    fun calculateStatus_expiryNullReturnsActiveWhenNotUsed() {
        // expiry = null -> ACTIVE gdy niewykorzystany
        assertEquals(
            VoucherStatus.ACTIVE,
            Voucher.calculateStatus(used = false, expiry = null, today = today)
        )
        assertEquals(
            VoucherStatus.ACTIVE,
            Voucher.calculateStatus(used = false, expiry = "", today = today)
        )
        assertEquals(
            VoucherStatus.ACTIVE,
            Voucher.calculateStatus(used = false, expiry = "   ", today = today)
        )
    }

    @Test
    fun calculateStatus_expiryNullReturnsUsedWhenUsed() {
        // used = true ma pierwszeństwo nad brakiem terminu (expiry = null) -> USED
        assertEquals(
            VoucherStatus.USED,
            Voucher.calculateStatus(used = true, expiry = null, today = today)
        )
    }

    @Test
    fun calculateExpiryFromDays_logic() {
        val issueDate = "2026-11-01"
        // 30 dni od daty wydania 2026-11-01 -> 2026-12-01
        assertEquals("2026-12-01", calculateExpiryFromDays(30, issueDate, today))
        // 7 dni od dzisiaj (brak daty wydania) -> 2026-11-17
        assertEquals("2026-11-17", calculateExpiryFromDays(7, null, today))
        assertEquals("2026-11-17", calculateExpiryFromDays(7, "", today))
        // Niepoprawna data wydania -> fallback na today
        assertEquals("2026-11-15", calculateExpiryFromDays(5, "invalid-date", today))
        // Poza zakresem 1..3650 lub null -> pusty string
        assertEquals("", calculateExpiryFromDays(null, issueDate, today))
        assertEquals("", calculateExpiryFromDays(0, issueDate, today))
        assertEquals("", calculateExpiryFromDays(-5, issueDate, today))
        assertEquals("", calculateExpiryFromDays(3651, issueDate, today))
    }
}
