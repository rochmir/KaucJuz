package pl.kaucjuz.app.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.domain.model.VoucherStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

enum class StatsPeriod { MONTH, YEAR, RANGE, ALL }

/** Ziarnistość słupków na osi czasu. */
enum class TimeGranularity { DAY, WEEK, MONTH, YEAR }

/** Trzy grupy statusów w statystykach (EXPIRING liczy się jako aktywny). */
enum class StatGroup { ACTIVE, USED, EXPIRED }

data class StatBarUi(val key: String, val label: String, val amountGr: Int, val count: Int)

data class TimeBucket(
    val key: String,
    val label: String,
    val start: LocalDate,
    val end: LocalDate,
    val amountGr: Int,
    val count: Int,
)

/** Liczby opakowań z bonów wybranego okresu; [vouchers] = ile bonów ma podane liczniki. */
data class PackageStats(val cans: Int = 0, val bottles: Int = 0, val other: Int = 0, val vouchers: Int = 0) {
    val total: Int get() = cans + bottles + other
}

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.MONTH,
    val periodLabel: String = "",
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val timeGranularity: TimeGranularity = TimeGranularity.WEEK,
    val timeBars: List<TimeBucket> = emptyList(),
    val selectedTimeKey: String? = null,
    val rangeTotalGr: Int = 0,
    val statusBars: List<StatBarUi> = emptyList(),
    val shopBars: List<StatBarUi> = emptyList(),
    val selectedStatus: StatGroup? = null,
    val selectedShop: String? = null,
    /** Podsumowanie zaznaczenia (czas, status i/lub sklep); bez zaznaczenia – całość okresu. */
    val detail: StatBarUi = StatBarUi("", "", 0, 0),
    val packages: PackageStats = PackageStats(),
)

private const val MAX_YEAR_BUCKETS = 30

private val MONTHS_SHORT_PL = listOf(
    "Sty", "Lut", "Mar", "Kwi", "Maj", "Cze",
    "Lip", "Sie", "Wrz", "Paź", "Lis", "Gru",
)

internal fun statGroup(v: Voucher): StatGroup = when (v.status) {
    VoucherStatus.USED -> StatGroup.USED
    VoucherStatus.EXPIRED -> StatGroup.EXPIRED
    else -> StatGroup.ACTIVE
}

/**
 * Data, wg której bon trafia do okresu: dzień wykorzystania, termin ważności, a bez terminu – dzień dodania.
 * Bony z archiwum liczą się tak samo jak pozostałe; wypada tylko usunięty bon.
 */
internal fun statDate(v: Voucher, zone: ZoneId = ZoneId.systemDefault()): LocalDate {
    if (v.used && v.usedAt != null) return Instant.ofEpochMilli(v.usedAt).atZone(zone).toLocalDate()
    v.expiry?.let { e -> runCatching { LocalDate.parse(e) }.getOrNull()?.let { return it } }
    return Instant.ofEpochMilli(v.createdAt).atZone(zone).toLocalDate()
}

internal fun shopOf(v: Voucher): String = v.networkId ?: "brak"

/**
 * Opakowania z własnych oryginalnych bonów (bez kopii z linków), także tych bez kwoty.
 * Inaczej niż w [statDate] liczy się data wydania, a bez niej dzień dodania.
 */
internal fun packageStats(
    vouchers: List<Voucher>,
    from: LocalDate? = null,
    to: LocalDate? = null,
    status: StatGroup? = null,
    shop: String? = null,
    zone: ZoneId = ZoneId.systemDefault(),
): PackageStats {
    val counted = vouchers.filter { v ->
        if (!v.isOwn || v.sourceId != null || v.deleted) return@filter false
        if (v.cans == null && v.bottles == null && v.otherPackages == null) return@filter false
        val date = v.issueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: Instant.ofEpochMilli(v.createdAt).atZone(zone).toLocalDate()
        (from == null || !date.isBefore(from)) &&
            (to == null || !date.isAfter(to)) &&
            (status == null || statGroup(v) == status) &&
            (shop == null || shopOf(v) == shop)
    }
    return PackageStats(
        cans = counted.sumOf { it.cans ?: 0 },
        bottles = counted.sumOf { it.bottles ?: 0 },
        other = counted.sumOf { it.otherPackages ?: 0 },
        vouchers = counted.size,
    )
}

/** Dobiera podział czasu dla własnego zakresu dat. */
internal fun rangeGranularity(from: LocalDate, to: LocalDate): TimeGranularity {
    val start = minOf(from, to)
    val end = maxOf(from, to)
    val daysInclusive = ChronoUnit.DAYS.between(start, end) + 1
    return when {
        daysInclusive <= 14 -> TimeGranularity.DAY
        !end.isAfter(start.plusMonths(3)) -> TimeGranularity.WEEK
        !end.isAfter(start.plusYears(2)) -> TimeGranularity.MONTH
        else -> TimeGranularity.YEAR
    }
}

/**
 * Dzieli bony na kubełki czasowe dla wybranego okresu. Bony bez kwoty są pomijane.
 * Daty wyliczane są przez [statDate]; w okresach ciągłych powstają także puste kubełki.
 */
internal fun buildTimeBuckets(
    vouchers: List<Voucher>,
    period: StatsPeriod,
    month: YearMonth = YearMonth.now(),
    year: Int = LocalDate.now().year,
    from: LocalDate? = null,
    to: LocalDate? = null,
    zone: ZoneId = ZoneId.systemDefault(),
): List<TimeBucket> {
    val dated = vouchers.mapNotNull { v ->
        val amt = v.amountGr ?: return@mapNotNull null
        statDate(v, zone) to amt
    }

    fun bucketFor(key: String, label: String, start: LocalDate, end: LocalDate): TimeBucket {
        var sum = 0
        var cnt = 0
        for ((d, amt) in dated) {
            if (!d.isBefore(start) && !d.isAfter(end)) {
                sum += amt
                cnt++
            }
        }
        return TimeBucket(key, label, start, end, sum, cnt)
    }

    fun clippedWeeks(rangeStart: LocalDate, rangeEnd: LocalDate, includeMonth: Boolean): List<TimeBucket> {
        val out = mutableListOf<TimeBucket>()
        var cur = rangeStart
        while (!cur.isAfter(rangeEnd)) {
            val daysToSunday = DayOfWeek.SUNDAY.value - cur.dayOfWeek.value
            val wEnd = minOf(cur.plusDays(daysToSunday.toLong()), rangeEnd)
            val label = if (!includeMonth) {
                if (cur == wEnd) "${cur.dayOfMonth}" else "${cur.dayOfMonth}–${wEnd.dayOfMonth}"
            } else {
                when {
                    cur == wEnd -> "%d.%02d".format(cur.dayOfMonth, cur.monthValue)
                    cur.monthValue == wEnd.monthValue && cur.year == wEnd.year ->
                        "${cur.dayOfMonth}–${wEnd.dayOfMonth}.${"%02d".format(wEnd.monthValue)}"
                    else -> "%d.%02d–\n%d.%02d".format(
                        cur.dayOfMonth, cur.monthValue, wEnd.dayOfMonth, wEnd.monthValue,
                    )
                }
            }
            out += bucketFor("${cur}_$wEnd", label, cur, wEnd)
            cur = wEnd.plusDays(1)
        }
        return out
    }

    return when (period) {
        StatsPeriod.YEAR -> (1..12).map { m ->
            val ym = YearMonth.of(year, m)
            bucketFor(
                key = "%04d-%02d".format(year, m),
                label = MONTHS_SHORT_PL[m - 1],
                start = ym.atDay(1),
                end = ym.atEndOfMonth(),
            )
        }

        StatsPeriod.MONTH -> clippedWeeks(month.atDay(1), month.atEndOfMonth(), includeMonth = false)

        StatsPeriod.ALL -> {
            if (dated.isEmpty()) return emptyList()
            val byYear = dated.groupBy { it.first.year }
            val years = byYear.keys.sorted()
            val minYear = years.first()
            val maxYear = years.last()
            val targetYears = if (maxYear - minYear < MAX_YEAR_BUCKETS) {
                (minYear..maxYear).toList()
            } else {
                years.takeLast(MAX_YEAR_BUCKETS)
            }
            targetYears.map { y ->
                val list = byYear[y].orEmpty()
                TimeBucket(
                    key = y.toString(),
                    label = y.toString(),
                    start = LocalDate.of(y, 1, 1),
                    end = LocalDate.of(y, 12, 31),
                    amountGr = list.sumOf { it.second },
                    count = list.size,
                )
            }
        }

        StatsPeriod.RANGE -> {
            if (from == null || to == null) return emptyList()
            val start = minOf(from, to)
            val end = maxOf(from, to)
            when (rangeGranularity(start, end)) {
                TimeGranularity.DAY -> buildList {
                    var cur = start
                    while (!cur.isAfter(end)) {
                        add(bucketFor(cur.toString(), "%d.%02d".format(cur.dayOfMonth, cur.monthValue), cur, cur))
                        cur = cur.plusDays(1)
                    }
                }

                TimeGranularity.WEEK -> clippedWeeks(start, end, includeMonth = true)

                TimeGranularity.MONTH -> buildList {
                    var ym = YearMonth.from(start)
                    val endYm = YearMonth.from(end)
                    while (!ym.isAfter(endYm)) {
                        val bStart = maxOf(ym.atDay(1), start)
                        val bEnd = minOf(ym.atEndOfMonth(), end)
                        val label = "${MONTHS_SHORT_PL[ym.monthValue - 1]}\n'${"%02d".format(ym.year % 100)}"
                        add(bucketFor("%04d-%02d".format(ym.year, ym.monthValue), label, bStart, bEnd))
                        ym = ym.plusMonths(1)
                    }
                }

                TimeGranularity.YEAR -> if (end.year - start.year < MAX_YEAR_BUCKETS) {
                    (start.year..end.year).map { y ->
                        val bStart = maxOf(LocalDate.of(y, 1, 1), start)
                        val bEnd = minOf(LocalDate.of(y, 12, 31), end)
                        bucketFor(y.toString(), y.toString(), bStart, bEnd)
                    }
                } else {
                    dated.filter { (d, _) -> !d.isBefore(start) && !d.isAfter(end) }
                        .groupBy { it.first.year }
                        .toSortedMap()
                        .entries
                        .take(MAX_YEAR_BUCKETS)
                        .map { (y, list) ->
                            val bStart = maxOf(LocalDate.of(y, 1, 1), start)
                            val bEnd = minOf(LocalDate.of(y, 12, 31), end)
                            TimeBucket(y.toString(), y.toString(), bStart, bEnd, list.sumOf { it.second }, list.size)
                        }
                }
            }
        }
    }
}

/** Zaokrągla maksimum wykresu w górę do „ładnej” wartości skali w groszach (pełne zł, poza <= 1 zł). */
internal fun niceScaleMaxGr(rawMaxGr: Int): Int {
    if (rawMaxGr <= 0) return 1000
    val smallSteps = intArrayOf(100, 200, 400, 500, 600, 800, 1000)
    for (step in smallSteps) {
        if (rawMaxGr <= step) return step
    }
    val rawZl = (rawMaxGr.toLong() + 99L) / 100L
    var pow10 = 10L
    while (pow10 * 10L < rawZl) {
        pow10 *= 10L
    }
    val steps = longArrayOf(1L, 2L, 3L, 4L, 5L, 6L, 8L, 10L)
    for (s in steps) {
        val candidateZl = s * pow10
        if (candidateZl >= rawZl) return (candidateZl * 100L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
    return (pow10 * 1000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

@HiltViewModel
class StatsViewModel @Inject constructor(
    voucherRepository: VoucherRepository,
    networkRepository: NetworkRepository,
) : ViewModel() {

    private data class Filter(
        val period: StatsPeriod = StatsPeriod.MONTH,
        val month: YearMonth = YearMonth.now(),
        val year: Int = LocalDate.now().year,
        val from: LocalDate? = null,
        val to: LocalDate? = null,
        val timeBucketKey: String? = null,
        val status: StatGroup? = null,
        val shop: String? = null,
    )

    private val filter = MutableStateFlow(Filter())

    val uiState: StateFlow<StatsUiState> = combine(
        voucherRepository.observeVouchers(),
        networkRepository.observe(),
        filter,
    ) { vouchers, networks, f ->
        val names = networks.associate { it.id to it.name }
        val (from, to) = when (f.period) {
            StatsPeriod.MONTH -> f.month.atDay(1) to f.month.atEndOfMonth()
            StatsPeriod.YEAR -> LocalDate.of(f.year, 1, 1) to LocalDate.of(f.year, 12, 31)
            StatsPeriod.RANGE -> f.from?.let { a -> f.to?.let { b -> minOf(a, b) to maxOf(a, b) } } ?: (null to null)
            StatsPeriod.ALL -> null to null
        }
        val inPeriod = vouchers.filter { v ->
            val d = statDate(v)
            v.amountGr != null && (from == null || !d.isBefore(from)) && (to == null || !d.isAfter(to))
        }
        val granularity = when (f.period) {
            StatsPeriod.MONTH -> TimeGranularity.WEEK
            StatsPeriod.YEAR -> TimeGranularity.MONTH
            StatsPeriod.ALL -> TimeGranularity.YEAR
            StatsPeriod.RANGE -> if (from != null && to != null) rangeGranularity(from, to) else TimeGranularity.DAY
        }
        val timeBars = buildTimeBuckets(
            vouchers = inPeriod,
            period = f.period,
            month = f.month,
            year = f.year,
            from = from,
            to = to,
        )
        val selectedBucket = f.timeBucketKey?.let { key -> timeBars.firstOrNull { it.key == key } }
        val inTime = if (selectedBucket == null) {
            inPeriod
        } else {
            inPeriod.filter { v ->
                val d = statDate(v)
                !d.isBefore(selectedBucket.start) && !d.isAfter(selectedBucket.end)
            }
        }

        fun bar(key: String, label: String, list: List<Voucher>) =
            StatBarUi(key, label, list.sumOf { it.amountGr ?: 0 }, list.size)

        val statusBars = StatGroup.entries.map { g -> bar(g.name, g.name, inTime.filter { statGroup(it) == g }) }
        val byStatus = if (f.status == null) inTime else inTime.filter { statGroup(it) == f.status }
        val shopBars = byStatus.groupBy(::shopOf).map { (id, list) ->
            bar(id, if (id == "brak") "Brak" else names[id] ?: id.replaceFirstChar { it.uppercase() }, list)
        }.sortedByDescending { it.amountGr }
        val selected = if (f.shop == null) byStatus else byStatus.filter { shopOf(it) == f.shop }

        StatsUiState(
            period = f.period,
            periodLabel = when (f.period) {
                StatsPeriod.MONTH -> "%02d.%d".format(f.month.monthValue, f.month.year)
                StatsPeriod.YEAR -> f.year.toString()
                StatsPeriod.RANGE -> if (from != null && to != null) "$from – $to" else ""
                StatsPeriod.ALL -> ""
            },
            from = from,
            to = to,
            timeGranularity = granularity,
            timeBars = timeBars,
            selectedTimeKey = selectedBucket?.key,
            rangeTotalGr = inPeriod.sumOf { it.amountGr ?: 0 },
            statusBars = statusBars,
            shopBars = shopBars,
            selectedStatus = f.status,
            selectedShop = f.shop,
            detail = bar("", "", selected),
            packages = packageStats(
                vouchers = vouchers,
                from = selectedBucket?.start ?: from,
                to = selectedBucket?.end ?: to,
                status = f.status,
                shop = f.shop,
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsUiState())

    fun setPeriod(p: StatsPeriod) = filter.update {
        it.copy(period = p, timeBucketKey = null, status = null, shop = null)
    }

    /** Strzałki: miesiąc/rok wstecz i do przodu; czyści zaznaczenie. */
    fun shift(delta: Int) = filter.update {
        when (it.period) {
            StatsPeriod.MONTH -> it.copy(
                month = it.month.plusMonths(delta.toLong()),
                timeBucketKey = null, status = null, shop = null,
            )
            StatsPeriod.YEAR -> it.copy(
                year = it.year + delta,
                timeBucketKey = null, status = null, shop = null,
            )
            else -> it
        }
    }

    fun setRange(from: LocalDate, to: LocalDate) = filter.update {
        it.copy(
            period = StatsPeriod.RANGE,
            from = minOf(from, to),
            to = maxOf(from, to),
            timeBucketKey = null,
            status = null,
            shop = null,
        )
    }

    /** Ponowne dotknięcie zaznaczonego słupka czasu zdejmuje filtr. */
    fun toggleTimeBucket(key: String) = filter.update {
        it.copy(timeBucketKey = if (it.timeBucketKey == key) null else key, shop = null)
    }

    /** Ponowne dotknięcie zaznaczonego słupka statusu zdejmuje filtr. */
    fun toggleStatus(g: StatGroup) = filter.update { it.copy(status = if (it.status == g) null else g, shop = null) }

    fun toggleShop(id: String) = filter.update { it.copy(shop = if (it.shop == id) null else id) }
}
