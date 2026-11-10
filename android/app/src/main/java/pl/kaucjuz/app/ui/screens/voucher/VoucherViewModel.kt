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
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.ShareRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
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
)

@HiltViewModel
class VoucherViewModel @Inject constructor(
    private val voucherRepository: VoucherRepository,
    private val networkRepository: NetworkRepository,
    private val shareRepository: ShareRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val _voucherId = MutableStateFlow(savedStateHandle.get<String>(Routes.ARG_ID).orEmpty())
    val voucherId: String get() = _voucherId.value

    fun setVoucherId(id: String) {
        if (id.isNotBlank() && _voucherId.value != id) {
            _voucherId.value = id
        }
    }

    private val _isQrMode = MutableStateFlow<Boolean?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val voucherFlow = _voucherId.flatMapLatest { id ->
        voucherRepository.observeVoucher(id)
    }

    val uiState: StateFlow<VoucherDetailsUiState> = combine(
        voucherFlow,
        networkRepository.observe(),
        shareRepository.observe(),
        _isQrMode,
    ) { voucher, networks, shares, isQrUserSelection ->
        val network = voucher?.let { v -> networks.find { it.id == v.networkId } }

        val now = System.currentTimeMillis()
        val isShared = shares.any { share ->
            !share.revoked && share.expiresAt > now && share.voucherIds.contains(_voucherId.value)
        }

        val qrMode = isQrUserSelection ?: (voucher?.codeType.equals("QR_CODE", ignoreCase = true))

        VoucherDetailsUiState(
            voucher = voucher,
            network = network,
            isQrMode = qrMode,
            isShared = isShared,
            isLoading = voucher == null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VoucherDetailsUiState(),
    )

    fun setQrMode(qr: Boolean) {
        _isQrMode.value = qr
    }

    suspend fun sync() {
        voucherRepository.sync()
    }

    suspend fun markUsed() {
        voucherRepository.markUsed(_voucherId.value)
    }

    suspend fun restore() {
        voucherRepository.restore(_voucherId.value)
    }

    suspend fun delete() {
        voucherRepository.delete(_voucherId.value)
    }
}
