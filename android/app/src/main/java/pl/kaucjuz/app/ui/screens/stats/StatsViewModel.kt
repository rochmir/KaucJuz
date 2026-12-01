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
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

enum class StatsPeriod { MONTH, YEAR, RANGE, ALL }

/** Trzy grupy statusów w statystykach (EXPIRING liczy się jako aktywny). */
enum class StatGroup { ACTIVE, USED, EXPIRED }

data class StatBarUi(val key: String, val label: String, val amountGr: Int, val count: Int)

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.MONTH,
    val periodLabel: String = "",
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val statusBars: List<StatBarUi> = emptyList(),
    val shopBars: List<StatBarUi> = emptyList(),
    val selectedStatus: StatGroup? = null,
    val selectedShop: String? = null,
    /** Podsumowanie zaznaczenia (status i/lub sklep); bez zaznaczenia – całość okresu. */
    val detail: StatBarUi = StatBarUi("", "", 0, 0),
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
            StatsPeriod.RANGE -> f.from to f.to
            StatsPeriod.ALL -> null to null
        }
        val inPeriod = vouchers.filter { v ->
            val d = statDate(v)
            v.amountGr != null && (from == null || !d.isBefore(from)) && (to == null || !d.isAfter(to))
        }
        fun shopOf(v: Voucher) = v.networkId ?: "brak"
        fun bar(key: String, label: String, list: List<Voucher>) =
            StatBarUi(key, label, list.sumOf { it.amountGr ?: 0 }, list.size)

        val statusBars = StatGroup.entries.map { g -> bar(g.name, g.name, inPeriod.filter { statGroup(it) == g }) }
        val byStatus = if (f.status == null) inPeriod else inPeriod.filter { statGroup(it) == f.status }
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
            from = f.from, to = f.to,
            statusBars = statusBars,
            shopBars = shopBars,
            selectedStatus = f.status,
            selectedShop = f.shop,
            detail = bar("", "", selected),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsUiState())

    fun setPeriod(p: StatsPeriod) = filter.update { it.copy(period = p) }

    /** Strzałki: miesiąc/rok wstecz i do przodu. */
    fun shift(delta: Int) = filter.update {
        when (it.period) {
            StatsPeriod.MONTH -> it.copy(month = it.month.plusMonths(delta.toLong()))
            StatsPeriod.YEAR -> it.copy(year = it.year + delta)
            else -> it
        }
    }

    fun setRange(from: LocalDate, to: LocalDate) =
        filter.update { it.copy(period = StatsPeriod.RANGE, from = from, to = to) }

    /** Ponowne dotknięcie zaznaczonego słupka zdejmuje filtr. */
    fun toggleStatus(g: StatGroup) = filter.update { it.copy(status = if (it.status == g) null else g, shop = null) }

    fun toggleShop(id: String) = filter.update { it.copy(shop = if (it.shop == id) null else id) }
}
