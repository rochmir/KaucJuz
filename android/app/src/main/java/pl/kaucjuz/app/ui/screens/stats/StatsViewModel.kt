package pl.kaucjuz.app.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.VoucherStatus
import javax.inject.Inject

data class NetworkStatItem(
    val networkId: String,
    val networkName: String,
    val amountGr: Int,
    val ratio: Float,
)

data class StatsUiState(
    val totalGr: Int = 0,
    val activeGr: Int = 0,
    val usedGr: Int = 0,
    val expiredGr: Int = 0,
    val networkStats: List<NetworkStatItem> = emptyList(),
    val isLoading: Boolean = false,
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    voucherRepository: VoucherRepository,
    networkRepository: NetworkRepository,
) : ViewModel() {

    val uiState: StateFlow<StatsUiState> = combine(
        voucherRepository.observeVouchers(),
        networkRepository.observe(),
    ) { vouchers, networks ->
        var totalGr = 0
        var activeGr = 0
        var usedGr = 0
        var expiredGr = 0

        val networkAmountMap = mutableMapOf<String, Int>()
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
                val netKey = v.networkId ?: "brak"
                networkAmountMap[netKey] = (networkAmountMap[netKey] ?: 0) + amount
            }
        }

        val totalFloat = totalGr.toFloat()
        val networkStats = networkAmountMap.map { (netId, amount) ->
            val name = if (netId == "brak") "Brak" else (networkMap[netId]?.name ?: netId.replaceFirstChar { it.uppercase() })
            val ratio = if (totalFloat > 0f) (amount / totalFloat).coerceIn(0f, 1f) else 0f
            NetworkStatItem(
                networkId = netId,
                networkName = name,
                amountGr = amount,
                ratio = ratio,
            )
        }.sortedByDescending { it.amountGr }

        StatsUiState(
            totalGr = totalGr,
            activeGr = activeGr,
            usedGr = usedGr,
            expiredGr = expiredGr,
            networkStats = networkStats,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StatsUiState(),
    )
}
