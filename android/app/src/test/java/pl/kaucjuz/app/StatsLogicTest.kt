package pl.kaucjuz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.domain.model.VoucherArchive
import pl.kaucjuz.app.ui.screens.stats.StatGroup
import pl.kaucjuz.app.ui.screens.stats.statDate
import pl.kaucjuz.app.ui.screens.stats.statGroup
import pl.kaucjuz.app.ui.screens.wallet.last30DaysSums
import java.time.LocalDate
import java.time.ZoneId

class StatsLogicTest {
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.of(2026, 12, 2)
    private fun ms(d: LocalDate) = d.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun last30Days_countsArchivedUsed_andIgnoresOldAndActive() {
        val vs = listOf(
            Voucher(id = "a", amountGr = 500, used = true, usedAt = ms(today.minusDays(5))),
            // w archiwum (użyty dawno temu względem godziny karencji), ale w oknie 30 dni
            Voucher(id = "b", amountGr = 300, used = true, usedAt = ms(today.minusDays(29))),
            Voucher(id = "c", amountGr = 700, used = true, usedAt = ms(today.minusDays(40))),
            Voucher(id = "d", amountGr = 200, expiry = today.minusDays(3).toString()),
            Voucher(id = "e", amountGr = 900, expiry = today.minusDays(60).toString()),
            Voucher(id = "f", amountGr = 100, expiry = today.plusDays(30).toString()),
            Voucher(id = "g", amountGr = null, used = true, usedAt = ms(today)),
        )
        assertEquals(800 to 200, last30DaysSums(vs, today))
    }

    @Test
    fun statDate_prefersUsedAt_thenExpiry_thenCreated() {
        assertEquals(today, statDate(Voucher(id = "x", used = true, usedAt = ms(today), expiry = "2020-01-01")))
        assertEquals(LocalDate.of(2026, 3, 4), statDate(Voucher(id = "y", expiry = "2026-03-04")))
        assertEquals(today, statDate(Voucher(id = "z", createdAt = ms(today))))
    }

    @Test
    fun statGroup_expiringCountsAsActive() {
        val soon = Voucher(id = "s", expiry = LocalDate.now().plusDays(2).toString())
        assertEquals(StatGroup.ACTIVE, statGroup(soon))
        assertEquals(StatGroup.USED, statGroup(Voucher(id = "u", used = true)))
    }

    @Test
    fun toArchive_backdatedUsedAtIsArchivedImmediately() {
        val now = 10_000_000_000L
        assertEquals(true, VoucherArchive.isArchived(true, now - VoucherArchive.HOLD_MS, now))
    }
}
