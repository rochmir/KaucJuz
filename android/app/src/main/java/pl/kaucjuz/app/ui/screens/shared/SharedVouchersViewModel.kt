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
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.Share
import pl.kaucjuz.app.domain.model.ShareRecipient
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.util.Money
import pl.kaucjuz.app.util.minuteTicker
import javax.inject.Inject

/** Pojedyncze aktywne udostępnienie konkretnego bonu. */
data class VoucherShareEntryUi(
    val share: Share,
    /** Imię znajomego, dla którego wysłano udostępnienie (null = zwykły link). */
    val recipientName: String? = null,
    /** Liczba unikalnych bonów w tym udostępnieniu. */
    val shareVoucherCount: Int = share.voucherIds.distinct().size,
)

/** Karta bonu z listą wszystkich jego aktywnych udostępnień. */
data class SharedVoucherGroupUi(
    val voucherId: String,
    val networkName: String,
    val letter: String,
    val colorHex: String?,
    val amount: String,
    val expiryIso: String?,
    val shares: List<VoucherShareEntryUi>,
)

data class SharedVouchersUiState(
    val items: List<SharedVoucherGroupUi> = emptyList(),
    val isRefreshing: Boolean = false,
    val isBusy: Boolean = false,
)

sealed interface SharedVouchersEvent {
    data class Message(@StringRes val resId: Int) : SharedVouchersEvent
    data class Text(val text: String) : SharedVouchersEvent
}

/** Aktywne udostępnienia pogrupowane po bonie; usuwanie pojedynczego bonu lub unieważnianie całego udostępnienia. */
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
        SharedVouchersUiState(
            items = groupSharesByVoucher(shares, vouchers, networks, recipients, now),
            isRefreshing = l.refreshing,
            isBusy = l.busy,
        )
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

    fun revoke(id: String) = runAction(R.string.community_toast_link_revoked) {
        shareRepository.revoke(id)
    }

    fun removeVoucher(shareId: String, voucherId: String) = runAction(R.string.shared_toast_voucher_removed) {
        shareRepository.removeVoucher(shareId, voucherId)
    }

    private fun runAction(@StringRes successMessage: Int, block: suspend () -> ApiResult<Unit>) {
        if (local.value.busy) return
        viewModelScope.launch {
            local.update { it.copy(busy = true) }
            val r = block()
            local.update { it.copy(busy = false) }
            if (r is ApiResult.Success) {
                eventChannel.trySend(SharedVouchersEvent.Message(successMessage))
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

/**
 * Grupuje aktywne (nieunieważnione i niewygasłe względem [now]) udostępnienia po bonie.
 * Zwraca listę bonów posortowaną malejąco po najnowszym udostępnieniu danego bonu.
 */
internal fun groupSharesByVoucher(
    shares: List<Share>,
    vouchers: List<Voucher>,
    networks: List<Network>,
    recipients: Map<String, ShareRecipient>,
    now: Long,
): List<SharedVoucherGroupUi> {
    val voucherById = vouchers.associateBy { it.id }
    val networkById = networks.associateBy { it.id }
    val entriesByVoucher = linkedMapOf<String, MutableList<VoucherShareEntryUi>>()

    shares
        .asSequence()
        .filter { !it.revoked && it.expiresAt > now }
        .sortedByDescending { it.createdAt }
        .forEach { share ->
            val distinctIds = share.voucherIds.distinct()
            if (distinctIds.isEmpty()) return@forEach
            val entry = VoucherShareEntryUi(
                share = share,
                recipientName = recipients[share.id]?.name,
                shareVoucherCount = distinctIds.size,
            )
            distinctIds.forEach { voucherId ->
                entriesByVoucher.getOrPut(voucherId) { mutableListOf() }.add(entry)
            }
        }

    return entriesByVoucher.entries
        .map { (voucherId, entries) ->
            val v = voucherById[voucherId]
            val n = v?.networkId?.let { networkById[it] }
            SharedVoucherGroupUi(
                voucherId = voucherId,
                networkName = n?.name ?: v?.networkId?.replaceFirstChar { it.uppercase() } ?: "Brak",
                letter = n?.letter ?: v?.networkId?.take(1)?.uppercase() ?: "?",
                colorHex = n?.color,
                amount = Money.format(v?.amountGr),
                expiryIso = v?.expiry,
                shares = entries.sortedByDescending { it.share.createdAt },
            )
        }
        .sortedWith(
            compareByDescending<SharedVoucherGroupUi> { group ->
                group.shares.maxOf { it.share.createdAt }
            }.thenBy { it.voucherId },
        )
}
