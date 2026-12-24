package pl.kaucjuz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.domain.model.VoucherArchive
import pl.kaucjuz.app.ui.screens.stats.PackageStats
import pl.kaucjuz.app.ui.screens.stats.StatGroup
import pl.kaucjuz.app.ui.screens.stats.StatsPeriod
import pl.kaucjuz.app.ui.screens.stats.TimeGranularity
import pl.kaucjuz.app.ui.screens.stats.buildTimeBuckets
import pl.kaucjuz.app.ui.screens.stats.niceScaleMaxGr
import pl.kaucjuz.app.ui.screens.stats.packageStats
import pl.kaucjuz.app.ui.screens.stats.rangeGranularity
import pl.kaucjuz.app.ui.screens.stats.statDate
import pl.kaucjuz.app.ui.screens.stats.statGroup
import pl.kaucjuz.app.ui.screens.wallet.last30DaysSums
import java.time.LocalDate
import java.time.YearMonth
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

    @Test
    fun yearBuckets_returns12MonthsIncludingEmpty_andRespectsYearBoundaries() {
        val vs = listOf(
            Voucher(id = "prev", amountGr = 900, expiry = "2025-12-31"),
            Voucher(id = "jan", amountGr = 500, expiry = "2026-01-01"),
            Voucher(id = "mar1", amountGr = 300, used = true, usedAt = ms(LocalDate.of(2026, 3, 10)), expiry = "2026-08-01"),
            Voucher(id = "mar2", amountGr = 200, createdAt = ms(LocalDate.of(2026, 3, 25))),
            Voucher(id = "nullAmt", amountGr = null, expiry = "2026-06-15"),
            Voucher(id = "dec", amountGr = 700, expiry = "2026-12-31"),
            Voucher(id = "next", amountGr = 800, expiry = "2027-01-01"),
        )
        val buckets = buildTimeBuckets(vs, StatsPeriod.YEAR, year = 2026, zone = zone)
        assertEquals(12, buckets.size)
        assertEquals(listOf("Sty", "Lut", "Mar", "Kwi", "Maj", "Cze", "Lip", "Sie", "Wrz", "Paź", "Lis", "Gru"), buckets.map { it.label })
        assertEquals(500, buckets[0].amountGr)
        assertEquals(0, buckets[1].amountGr)
        assertEquals(500, buckets[2].amountGr)
        assertEquals(2, buckets[2].count)
        assertEquals(0, buckets[5].amountGr)
        assertEquals(0, buckets[5].count)
        assertEquals(700, buckets[11].amountGr)
    }

    @Test
    fun monthBuckets_clipsMondayToSundayWeeksToMonthBoundaries() {
        val decVs = listOf(
            Voucher(id = "d1", amountGr = 100, expiry = "2026-12-01"),
            Voucher(id = "d6", amountGr = 250, expiry = "2026-12-06"),
            Voucher(id = "d7", amountGr = 400, expiry = "2026-12-07"),
            Voucher(id = "d31", amountGr = 600, expiry = "2026-12-31"),
            Voucher(id = "out", amountGr = 999, expiry = "2027-01-01"),
        )
        val decBuckets = buildTimeBuckets(decVs, StatsPeriod.MONTH, month = YearMonth.of(2026, 12), zone = zone)
        assertEquals(listOf("1–6", "7–13", "14–20", "21–27", "28–31"), decBuckets.map { it.label })
        assertEquals(350, decBuckets[0].amountGr)
        assertEquals(400, decBuckets[1].amountGr)
        assertEquals(0, decBuckets[2].amountGr)
        assertEquals(600, decBuckets[4].amountGr)

        // Listopad 2026: 1.11 to niedziela, 30.11 to poniedziałek -> pojedyncze dni na końcach
        val novBuckets = buildTimeBuckets(emptyList(), StatsPeriod.MONTH, month = YearMonth.of(2026, 11), zone = zone)
        assertEquals(listOf("1", "2–8", "9–15", "16–22", "23–29", "30"), novBuckets.map { it.label })

        // Rok przestępny (luty 2024: 29 dni)
        val febBuckets = buildTimeBuckets(emptyList(), StatsPeriod.MONTH, month = YearMonth.of(2024, 2), zone = zone)
        assertEquals(listOf("1–4", "5–11", "12–18", "19–25", "26–29"), febBuckets.map { it.label })
    }

    @Test
    fun allBuckets_emptyReturnsEmpty_andFillsGapYears() {
        assertEquals(emptyList<Any>(), buildTimeBuckets(emptyList(), StatsPeriod.ALL, zone = zone))
        assertEquals(
            emptyList<Any>(),
            buildTimeBuckets(listOf(Voucher(id = "n", amountGr = null, expiry = "2026-05-01")), StatsPeriod.ALL, zone = zone),
        )

        val vs = listOf(
            Voucher(id = "a", amountGr = 300, expiry = "2023-05-01"),
            Voucher(id = "b", amountGr = 700, expiry = "2026-02-10"),
        )
        val buckets = buildTimeBuckets(vs, StatsPeriod.ALL, zone = zone)
        assertEquals(listOf("2023", "2024", "2025", "2026"), buckets.map { it.label })
        assertEquals(listOf(300, 0, 0, 700), buckets.map { it.amountGr })
    }

    @Test
    fun rangeBuckets_singleDay_andUpTo14DaysCrossingYearBoundary() {
        val singleDay = LocalDate.of(2026, 12, 3)
        val vsSingle = listOf(
            Voucher(id = "in", amountGr = 550, expiry = "2026-12-03"),
            Voucher(id = "prev", amountGr = 100, expiry = "2026-12-02"),
        )
        val singleBuckets = buildTimeBuckets(vsSingle, StatsPeriod.RANGE, from = singleDay, to = singleDay, zone = zone)
        assertEquals(1, singleBuckets.size)
        assertEquals("3.12", singleBuckets[0].label)
        assertEquals(singleDay, singleBuckets[0].start)
        assertEquals(singleDay, singleBuckets[0].end)
        assertEquals(550, singleBuckets[0].amountGr)

        val start = LocalDate.of(2026, 12, 29)
        val end = LocalDate.of(2027, 1, 4)
        assertEquals(TimeGranularity.DAY, rangeGranularity(start, end))
        val vsCross = listOf(
            Voucher(id = "y1", amountGr = 200, expiry = "2026-12-31"),
            Voucher(id = "y2", amountGr = 450, expiry = "2027-01-01"),
        )
        val crossBuckets = buildTimeBuckets(vsCross, StatsPeriod.RANGE, from = start, to = end, zone = zone)
        assertEquals(listOf("29.12", "30.12", "31.12", "1.01", "2.01", "3.01", "4.01"), crossBuckets.map { it.label })
        assertEquals(200, crossBuckets[2].amountGr)
        assertEquals(450, crossBuckets[3].amountGr)

        assertEquals(TimeGranularity.DAY, rangeGranularity(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 14)))
        assertEquals(TimeGranularity.WEEK, rangeGranularity(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 15)))
    }

    @Test
    fun rangeBuckets_weeksMonthsAndYears_clippedToRangeAndYearBoundary() {
        assertEquals(emptyList<Any>(), buildTimeBuckets(emptyList(), StatsPeriod.RANGE, from = null, to = null, zone = zone))

        // Tygodniami na przełomie roku
        val wStart = LocalDate.of(2026, 12, 20)
        val wEnd = LocalDate.of(2027, 1, 15)
        assertEquals(TimeGranularity.WEEK, rangeGranularity(wStart, wEnd))
        val weekBuckets = buildTimeBuckets(
            listOf(Voucher(id = "nye", amountGr = 300, expiry = "2027-01-01")),
            StatsPeriod.RANGE,
            from = wStart,
            to = wEnd,
            zone = zone,
        )
        assertEquals(listOf("20.12", "21–27.12", "28.12–\n3.01", "4–10.01", "11–15.01"), weekBuckets.map { it.label })
        assertEquals(300, weekBuckets[2].amountGr)

        // Miesiącami na przełomie roku z przyciętymi krańcami
        val mStart = LocalDate.of(2026, 11, 15)
        val mEnd = LocalDate.of(2027, 2, 20)
        assertEquals(TimeGranularity.MONTH, rangeGranularity(mStart, mEnd))
        val monthBuckets = buildTimeBuckets(
            listOf(
                Voucher(id = "before", amountGr = 100, expiry = "2026-11-10"),
                Voucher(id = "inStart", amountGr = 200, expiry = "2026-11-15"),
                Voucher(id = "inEnd", amountGr = 350, expiry = "2027-02-20"),
                Voucher(id = "after", amountGr = 400, expiry = "2027-02-21"),
            ),
            StatsPeriod.RANGE,
            from = mStart,
            to = mEnd,
            zone = zone,
        )
        assertEquals(listOf("Lis\n'26", "Gru\n'26", "Sty\n'27", "Lut\n'27"), monthBuckets.map { it.label })
        assertEquals(mStart, monthBuckets.first().start)
        assertEquals(LocalDate.of(2026, 11, 30), monthBuckets.first().end)
        assertEquals(LocalDate.of(2027, 2, 1), monthBuckets.last().start)
        assertEquals(mEnd, monthBuckets.last().end)
        assertEquals(listOf(200, 0, 0, 350), monthBuckets.map { it.amountGr })

        // Latami (> 2 lata) z przyciętymi krańcami
        val yStart = LocalDate.of(2024, 6, 15)
        val yEnd = LocalDate.of(2027, 3, 10)
        assertEquals(TimeGranularity.YEAR, rangeGranularity(yStart, yEnd))
        val yearBuckets = buildTimeBuckets(emptyList(), StatsPeriod.RANGE, from = yStart, to = yEnd, zone = zone)
        assertEquals(listOf("2024", "2025", "2026", "2027"), yearBuckets.map { it.label })
        assertEquals(yStart, yearBuckets.first().start)
        assertEquals(yEnd, yearBuckets.last().end)
    }

    @Test
    fun packageStats_countsOwnOriginalsByIssueDate() {
        val dec = LocalDate.of(2026, 12, 1)
        val vs = listOf(
            // bez kwoty, termin poza okresem: liczy się data wydania
            Voucher(id = "a", networkId = "lidl", cans = 3, bottles = 1, issueDate = "2026-12-05", expiry = "2027-03-01"),
            Voucher(id = "b", otherPackages = 4, used = true, createdAt = ms(dec.plusDays(20))),
            Voucher(id = "zero", cans = 0, issueDate = "2026-12-06"),
            Voucher(id = "old", cans = 100, issueDate = "2026-11-30", expiry = "2026-12-20"),
            Voucher(id = "foreign", cans = 100, issueDate = "2026-12-05", isOwn = false),
            Voucher(id = "copy", cans = 100, issueDate = "2026-12-05", sourceId = "src"),
            Voucher(id = "deleted", cans = 100, issueDate = "2026-12-05", deleted = true),
            Voucher(id = "none", amountGr = 500, issueDate = "2026-12-05"),
        )
        val to = LocalDate.of(2026, 12, 31)
        val all = packageStats(vs, dec, to, zone = zone)
        assertEquals(PackageStats(cans = 3, bottles = 1, other = 4, vouchers = 3), all)
        assertEquals(8, all.total)
        assertEquals(PackageStats(cans = 3, bottles = 1, vouchers = 1), packageStats(vs, dec, to, shop = "lidl", zone = zone))
        assertEquals(PackageStats(other = 4, vouchers = 1), packageStats(vs, dec, to, status = StatGroup.USED, zone = zone))
        // zaznaczony kubełek czasu
        assertEquals(PackageStats(other = 4, vouchers = 1), packageStats(vs, dec.plusDays(14), to, zone = zone))
        assertEquals(PackageStats(), packageStats(emptyList(), zone = zone))
    }

    @Test
    fun niceScaleMaxGr_roundsToCleanAmounts() {
        assertEquals(1000, niceScaleMaxGr(0))
        assertEquals(100, niceScaleMaxGr(50))
        assertEquals(200, niceScaleMaxGr(150))
        assertEquals(500, niceScaleMaxGr(500))
        assertEquals(2000, niceScaleMaxGr(1001))
        assertEquals(3000, niceScaleMaxGr(2350))
        assertEquals(8000, niceScaleMaxGr(6200))
        assertEquals(10000, niceScaleMaxGr(10000))
        assertEquals(20000, niceScaleMaxGr(12000))
    }
}
