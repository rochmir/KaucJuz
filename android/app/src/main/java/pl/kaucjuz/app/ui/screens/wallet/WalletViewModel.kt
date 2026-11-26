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
)

@HiltViewModel
class WalletViewModel @Inject constructor(
    private val voucherRepository: VoucherRepository,
    private val networkRepository: NetworkRepository,
) : ViewModel() {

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
        _isRefreshing,
        _selectionState,
    ) { vouchers, networks, filter, refreshing, selection ->
        var totalGr = 0
        var activeGr = 0
        var usedGr = 0
        var expiredGr = 0

        val networkMap = networks.associateBy { it.id }

        for (v in vouchers) {
            val amount = v.amountGr
            if (amount != null) {
                totalGr += amount
                when (v.status) {
                    VoucherStatus.USED -> usedGr += amount
                    VoucherStatus.EXPIRED -> expiredGr += amount
                    VoucherStatus.ACTIVE, VoucherStatus.EXPIRING -> activeGr += amount
                }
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

        val filtered = if (filter == "wszystkie") {
            allSorted
        } else {
            allSorted.filter { it.networkId == filter }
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
            vouchers.any { it.id == id && it.isOwn && !it.used }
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
            selectedFilter = filter,
            vouchers = items,
            isRefreshing = refreshing,
            isEmpty = vouchers.isEmpty(),
            isSelectionMode = selection.isSelectionMode,
            selectedVoucherIds = validSelectedIds,
            selectedSumGr = selectedSum,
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

    fun selectFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val syncJob = async { voucherRepository.sync() }
                val netJob = async { networkRepository.refresh() }
                syncJob.await()
                netJob.await()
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
            voucherRepository.sync()
            networkRepository.refresh()
        }
    }
}

/** Klucz w SavedStateHandle wpisu WALLET: id sieci albo "wszystkie". */
const val ARG_WALLET_FILTER = "walletFilter"
