package pl.kaucjuz.app.ui.screens.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.ShareRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.Voucher
import javax.inject.Inject

data class ShareUiState(
    val loading: Boolean = true,
    val voucher: Voucher? = null,
    val network: Network? = null,
    val days: Int = 7,
    val creating: Boolean = false,
    val url: String? = null,
    /** Komunikat bledu (juz po polsku) albo null. */
    val error: String? = null,
    val networkError: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ShareViewModel @Inject constructor(
    private val voucherRepository: VoucherRepository,
    private val networkRepository: NetworkRepository,
    private val shareRepository: ShareRepository,
) : ViewModel() {

    private data class Local(
        val voucherId: String? = null,
        val days: Int = 7,
        val creating: Boolean = false,
        val url: String? = null,
        val error: String? = null,
        val networkError: Boolean = false,
    )

    private data class Loaded(val id: String?, val voucher: Voucher?)

    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<ShareUiState> = combine(
        local,
        local.map { it.voucherId }.distinctUntilChanged().flatMapLatest { id ->
            if (id == null) flowOf(Loaded(null, null))
            else voucherRepository.observeVoucher(id).map { Loaded(id, it) }
        },
        networkRepository.observe(),
    ) { l, loaded, networks ->
        val voucher = loaded.voucher
        ShareUiState(
            loading = l.voucherId == null || loaded.id != l.voucherId,
            voucher = voucher,
            network = voucher?.let { v -> networks.find { it.id == v.networkId } },
            days = l.days,
            creating = l.creating,
            url = l.url,
            error = l.error,
            networkError = l.networkError,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ShareUiState())

    fun load(voucherId: String) {
        local.update { if (it.voucherId == voucherId) it else Local(voucherId = voucherId) }
    }

    fun setDays(days: Int) {
        local.update { it.copy(days = days) }
    }

    fun create() {
        val s = local.value
        val id = s.voucherId ?: return
        if (s.creating) return
        viewModelScope.launch {
            local.update { it.copy(creating = true, error = null, networkError = false) }
            val r = shareRepository.create(listOf(id), s.days)
            local.update {
                when (r) {
                    is ApiResult.Success -> it.copy(creating = false, url = r.data.url)
                    is ApiResult.Error -> it.copy(creating = false, error = r.message.ifBlank { r.type.defaultMessage })
                    is ApiResult.NetworkError -> it.copy(creating = false, error = null, networkError = true)
                }
            }
        }
    }
}
