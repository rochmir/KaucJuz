package pl.kaucjuz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.domain.model.VoucherStatus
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
}
