package pl.kaucjuz.app.ui.screens.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.notifications.NotificationCenterRepository
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.domain.model.VoucherStatus
import pl.kaucjuz.app.util.Dates
import pl.kaucjuz.app.util.Money
import javax.inject.Inject

data class WalletSums(
    val activeGr: Int = 0,
    val totalGr: Int = 0,
    val usedGr: Int = 0,
    val expiredGr: Int = 0,
)

data class VoucherItemUi(
    val voucher: Voucher,
    val network: Network?,
    val formattedAmount: String,
    val formattedExpiry: String,
    val daysUntilExpiry: Long?,
    val isFaded: Boolean,
)

data class WalletUiState(
    val sums: WalletSums = WalletSums(),
    val availableNetworks: List<Network> = emptyList(),
    val selectedFilter: String = "wszystkie",
    val vouchers: List<VoucherItemUi> = emptyList(),
    val isRefreshing: Boolean = false,
    val isEmpty: Boolean = true,
    val isSelectionMode: Boolean = false,
    val selectedVoucherIds: Set<String> = emptySet(),
    val selectedSumGr: Int = 0,
    /** Udostępnić można tylko własne bony; grupowe wykorzystanie działa na każdym bonie rodzinnym. */
    val selectedAllOwn: Boolean = true,
)

@HiltViewModel
class WalletViewModel @Inject constructor(
    private val voucherRepository: VoucherRepository,
    private val networkRepository: NetworkRepository,
    private val notificationCenterRepository: NotificationCenterRepository,
    avatarStore: pl.kaucjuz.app.data.session.AvatarStore,
) : ViewModel() {

    val avatar = avatarStore.bitmap

    val unreadNotificationsCount: StateFlow<Int> = notificationCenterRepository.unreadCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private data class SelectionState(
        val isSelectionMode: Boolean = false,
        val selectedIds: Set<String> = emptySet(),
    )

    private val _selectedFilter = MutableStateFlow("wszystkie")
    private val _isRefreshing = MutableStateFlow(false)
    private val _selectionState = MutableStateFlow(SelectionState())

    val uiState: StateFlow<WalletUiState> = combine(
        voucherRepository.observeWalletVouchers(),
        networkRepository.observe(),
        _selectedFilter,
        combine(_isRefreshing, _selectionState) { r, sel -> r to sel },
        voucherRepository.observeVouchers(),
    ) { vouchers, networks, filter, (refreshing, selection), allVouchers ->
        var totalGr = 0
        var activeGr = 0
        val sums30 = last30DaysSums(allVouchers)
        val usedGr = sums30.first
        val expiredGr = sums30.second

        val networkMap = networks.associateBy { it.id }

        for (v in vouchers) {
            val amount = v.amountGr
            if (amount != null) {
                totalGr += amount
                if (v.status == VoucherStatus.ACTIVE || v.status == VoucherStatus.EXPIRING) activeGr += amount
            }
        }

        val presentNetworkIds = vouchers.mapNotNull { it.networkId }.toSet()
        val availableNetworks = networks.filter { it.id in presentNetworkIds }

        // Sortowanie: najpierw aktywne i kończące się wg terminu rosnąco (brak terminu na końcu), potem reszta wg terminu (brak terminu na końcu)
        val activeAndExpiring = vouchers
            .filter { it.status == VoucherStatus.ACTIVE || it.status == VoucherStatus.EXPIRING }
            .sortedWith(compareBy<Voucher> { it.expiry == null }.thenBy { it.expiry })
        val rest = vouchers
            .filter { it.status != VoucherStatus.ACTIVE && it.status != VoucherStatus.EXPIRING }
            .sortedWith(compareBy<Voucher> { it.expiry == null }.thenBy { it.expiry })

        val allSorted = activeAndExpiring + rest

        // po zniknięciu ostatniego bonu sieci jej filtr nie może ukrywać reszty portfela
        val activeFilter = filter.takeIf { it in presentNetworkIds } ?: "wszystkie"
        val filtered = if (activeFilter == "wszystkie") {
            allSorted
        } else {
            allSorted.filter { it.networkId == activeFilter }
        }

        val items = filtered.map { v ->
            val net = v.networkId?.let { networkMap[it] }
            val days = v.expiry?.let { Dates.daysUntil(it) }
            val isFaded = v.status == VoucherStatus.USED || v.status == VoucherStatus.EXPIRED
            val formattedExp = if (!v.expiry.isNullOrBlank()) Dates.formatDisplayDate(v.expiry) else "bez terminu"
            VoucherItemUi(
                voucher = v,
                network = net,
                formattedAmount = Money.format(v.amountGr),
                formattedExpiry = formattedExp,
                daysUntilExpiry = days,
                isFaded = isFaded,
            )
        }

        val validSelectedIds = selection.selectedIds.filter { id ->
            vouchers.any { it.id == id && !it.used && it.status != VoucherStatus.EXPIRED }
        }.toSet()
        val selectedSum = vouchers
            .filter { it.id in validSelectedIds }
            .mapNotNull { it.amountGr }
            .sum()

        WalletUiState(
            sums = WalletSums(
                activeGr = activeGr,
                totalGr = totalGr,
                usedGr = usedGr,
                expiredGr = expiredGr,
            ),
            availableNetworks = availableNetworks,
            selectedFilter = activeFilter,
            vouchers = items,
            isRefreshing = refreshing,
            isEmpty = vouchers.isEmpty(),
            isSelectionMode = selection.isSelectionMode,
            selectedVoucherIds = validSelectedIds,
            selectedSumGr = selectedSum,
            selectedAllOwn = vouchers.filter { it.id in validSelectedIds }.all { it.isOwn },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WalletUiState(),
    )

    fun enterSelectionMode(voucherId: String) {
        _selectionState.value = SelectionState(
            isSelectionMode = true,
            selectedIds = setOf(voucherId),
        )
    }

    fun toggleSelection(voucherId: String) {
        _selectionState.update { current ->
            val newSet = if (voucherId in current.selectedIds) {
                current.selectedIds - voucherId
            } else {
                current.selectedIds + voucherId
            }
            current.copy(selectedIds = newSet)
        }
    }

    fun exitSelectionMode() {
        _selectionState.value = SelectionState(
            isSelectionMode = false,
            selectedIds = emptySet(),
        )
    }

    /** Grupowe wykorzystanie zaznaczonych bonów; [toArchive] od razu przenosi je do archiwum. */
    fun useSelected(toArchive: Boolean) {
        val ids = _selectionState.value.selectedIds.toList()
        exitSelectionMode()
        viewModelScope.launch { ids.forEach { voucherRepository.markUsed(it, toArchive) } }
    }

    fun selectFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val syncJob = async { voucherRepository.sync() }
                val netJob = async { networkRepository.refresh() }
                val notifJob = async { notificationCenterRepository.refresh(force = true) }
                syncJob.await()
                netJob.await()
                notifJob.await()
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    /** Cichy sync na pierwszym planie (wywoływany co 15 s z ekranu). */
    suspend fun syncQuietly() {
        voucherRepository.syncQuietly()
    }

    fun onResume() {
        viewModelScope.launch {
            val syncJob = async { voucherRepository.sync() }
            val netJob = async { networkRepository.refresh() }
            val notifJob = async { notificationCenterRepository.refresh(force = false) }
            syncJob.await()
            netJob.await()
            notifJob.await()
        }
    }
}

/** Klucz w SavedStateHandle wpisu WALLET: id sieci albo "wszystkie". */
const val ARG_WALLET_FILTER = "walletFilter"

/**
 * Wykorzystane / przeterminowane w ostatnich 30 dniach (kwoty w gr). Liczy też bony z archiwum;
 * dopiero usunięcie bonu wyrzuca go ze statystyk.
 */
internal fun last30DaysSums(all: List<Voucher>, today: java.time.LocalDate = java.time.LocalDate.now()): Pair<Int, Int> {
    val from = today.minusDays(30)
    val fromMs = from.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    var used = 0
    var expired = 0
    for (v in all) {
        val amount = v.amountGr ?: continue
        if (v.used) {
            if ((v.usedAt ?: 0L) >= fromMs) used += amount
        } else if (v.status == VoucherStatus.EXPIRED) {
            val exp = v.expiry?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
            if (exp != null && !exp.isBefore(from)) expired += amount
        }
    }
    return used to expired
}
