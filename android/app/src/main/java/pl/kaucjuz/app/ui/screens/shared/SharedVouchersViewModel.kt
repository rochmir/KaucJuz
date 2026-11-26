package pl.kaucjuz.app.ui.screens.shared

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.ShareRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.Share
import pl.kaucjuz.app.util.Money
import pl.kaucjuz.app.util.minuteTicker
import javax.inject.Inject

data class SharedVoucherRow(
    val id: String,
    val networkName: String,
    val letter: String,
    val colorHex: String?,
    val amount: String,
    val expiryIso: String?,
)

data class ShareItemUi(
    val share: Share,
    val vouchers: List<SharedVoucherRow>,
    /** Imię znajomego, dla którego wysłano udostępnienie (null = zwykły link). */
    val recipientName: String? = null,
)

data class SharedVouchersUiState(
    val items: List<ShareItemUi> = emptyList(),
    val isRefreshing: Boolean = false,
    val isBusy: Boolean = false,
)

sealed interface SharedVouchersEvent {
    data class Message(@StringRes val resId: Int) : SharedVouchersEvent
    data class Text(val text: String) : SharedVouchersEvent
}

/** Aktywne udostępnienia (linki) wraz z ich bonami; unieważnianie po potwierdzeniu. */
@HiltViewModel
class SharedVouchersViewModel @Inject constructor(
    private val shareRepository: ShareRepository,
    voucherRepository: VoucherRepository,
    networkRepository: NetworkRepository,
) : ViewModel() {

    private data class Local(val refreshing: Boolean = false, val busy: Boolean = false)

    private val local = MutableStateFlow(Local())
    private val eventChannel = Channel<SharedVouchersEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    val uiState: StateFlow<SharedVouchersUiState> = combine(
        shareRepository.observe(),
        voucherRepository.observeVouchers(),
        networkRepository.observe(),
        minuteTicker(),
        combine(local, shareRepository.recipients) { l, r -> l to r },
    ) { shares, vouchers, networks, now, (l, recipients) ->
        val byId = vouchers.associateBy { it.id }
        val netById = networks.associateBy { it.id }
        val items = shares
            .filter { !it.revoked && it.expiresAt > now }
            .sortedByDescending { it.createdAt }
            .map { share ->
                ShareItemUi(
                    share = share,
                    recipientName = recipients[share.id]?.name,
                    vouchers = share.voucherIds.mapNotNull { id ->
                        val v = byId[id] ?: return@mapNotNull null
                        val n = v.networkId?.let { netById[it] }
                        SharedVoucherRow(
                            id = v.id,
                            networkName = n?.name ?: v.networkId?.replaceFirstChar { it.uppercase() } ?: "Brak",
                            letter = n?.letter ?: v.networkId?.take(1)?.uppercase() ?: "?",
                            colorHex = n?.color,
                            amount = Money.format(v.amountGr),
                            expiryIso = v.expiry,
                        )
                    },
                )
            }
        SharedVouchersUiState(items = items, isRefreshing = l.refreshing, isBusy = l.busy)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SharedVouchersUiState())

    fun onResume() = refresh(silent = true)

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) local.update { it.copy(refreshing = true) }
            val r = shareRepository.refresh()
            local.update { it.copy(refreshing = false) }
            if (!silent) report(r)
        }
    }

    fun revoke(id: String) {
        if (local.value.busy) return
        viewModelScope.launch {
            local.update { it.copy(busy = true) }
            val r = shareRepository.revoke(id)
            local.update { it.copy(busy = false) }
            if (r is ApiResult.Success) {
                eventChannel.trySend(SharedVouchersEvent.Message(R.string.community_toast_link_revoked))
            } else {
                report(r)
            }
        }
    }

    fun toast(@StringRes resId: Int) {
        eventChannel.trySend(SharedVouchersEvent.Message(resId))
    }

    private fun report(result: ApiResult<*>) {
        when (result) {
            is ApiResult.Error -> eventChannel.trySend(
                SharedVouchersEvent.Text(result.message.ifBlank { result.type.defaultMessage }),
            )
            is ApiResult.NetworkError -> eventChannel.trySend(SharedVouchersEvent.Message(R.string.community_toast_network))
            is ApiResult.Success -> Unit
        }
    }
}
