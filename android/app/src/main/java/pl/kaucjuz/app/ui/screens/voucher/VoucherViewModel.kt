package pl.kaucjuz.app.ui.screens.voucher

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import pl.kaucjuz.app.data.repository.GroupRepository
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.ShareRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.CodeKind
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.ui.navigation.Routes
import javax.inject.Inject

data class VoucherDetailsUiState(
    val voucher: Voucher? = null,
    val network: Network? = null,
    val isQrMode: Boolean = false,
    val isShared: Boolean = false,
    val isLoading: Boolean = true,
    val inGroup: Boolean = false,
)

data class UsedResult(val networkFilter: String?)

@HiltViewModel
class VoucherViewModel @Inject constructor(
    private val voucherRepository: VoucherRepository,
    private val networkRepository: NetworkRepository,
    private val shareRepository: ShareRepository,
    private val groupRepository: GroupRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val _voucherId = MutableStateFlow(savedStateHandle.get<String>(Routes.ARG_ID).orEmpty())
    val voucherId: String get() = _voucherId.value

    fun setVoucherId(id: String) {
        if (id.isNotBlank() && _voucherId.value != id) {
            _voucherId.value = id
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val voucherFlow = _voucherId.flatMapLatest { id ->
        voucherRepository.observeVoucher(id)
    }

    val uiState: StateFlow<VoucherDetailsUiState> = combine(
        voucherFlow,
        networkRepository.observe(),
        shareRepository.observe(),
        groupRepository.group,
    ) { voucher, networks, shares, group ->
        val network = voucher?.let { v -> networks.find { it.id == v.networkId } }

        val now = System.currentTimeMillis()
        val isShared = shares.any { share ->
            !share.revoked && share.expiresAt > now && share.voucherIds.contains(_voucherId.value)
        }

        val qrMode = voucher?.codeKind == CodeKind.QR

        VoucherDetailsUiState(
            voucher = voucher,
            network = network,
            isQrMode = qrMode,
            isShared = isShared,
            isLoading = voucher == null,
            inGroup = group != null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VoucherDetailsUiState(),
    )

    suspend fun sync() {
        voucherRepository.sync()
    }

    suspend fun syncQuietly() {
        voucherRepository.syncQuietly()
    }

    /**
     * Oznacza bon jako wykorzystany. Zwraca null przy niepowodzeniu; w przeciwnym razie
     * [UsedResult] z filtrem sieci portfela (null = „wszystkie”, gdy w sieci nie zostały aktywne bony).
     */
    suspend fun markUsed(): UsedResult? {
        val networkId = uiState.value.voucher?.networkId
        if (!voucherRepository.markUsed(_voucherId.value)) return null
        val remaining = if (networkId != null) voucherRepository.countActiveByNetwork(networkId) else 0
        return UsedResult(if (networkId != null && remaining > 0) networkId else null)
    }

    suspend fun restore(): Boolean = voucherRepository.restore(_voucherId.value)

    suspend fun delete(): Boolean = voucherRepository.delete(_voucherId.value)

    suspend fun setFamily(family: Boolean): Boolean = voucherRepository.setFamily(_voucherId.value, family)
}
