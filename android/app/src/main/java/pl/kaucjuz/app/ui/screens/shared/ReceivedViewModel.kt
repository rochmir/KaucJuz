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
import pl.kaucjuz.app.data.remote.ApiErrorType
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.FriendRepository
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.ReceivedShare
import javax.inject.Inject

data class ReceivedUiState(
    val received: List<ReceivedShare> = emptyList(),
    val networks: Map<String, Network> = emptyMap(),
    val isRefreshing: Boolean = false,
    val isBusy: Boolean = false,
    val addingKey: Pair<String, String>? = null,
)

sealed interface ReceivedEvent {
    data class Message(@StringRes val resId: Int) : ReceivedEvent
    data class Text(val text: String) : ReceivedEvent
}

/** Otrzymane bony od znajomych wraz z dodawaniem do portfela i odświeżaniem. */
@HiltViewModel
class ReceivedViewModel @Inject constructor(
    private val friendRepository: FriendRepository,
    private val voucherRepository: VoucherRepository,
    networkRepository: NetworkRepository,
) : ViewModel() {

    private data class Local(
        val refreshing: Boolean = false,
        val busy: Boolean = false,
        val addingKey: Pair<String, String>? = null,
        val addedKeys: Set<Pair<String, String>> = emptySet(),
    )

    private val local = MutableStateFlow(Local())
    private val eventChannel = Channel<ReceivedEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    val uiState: StateFlow<ReceivedUiState> = combine(
        friendRepository.received,
        networkRepository.observe(),
        local,
    ) { received, networks, l ->
        ReceivedUiState(
            received = filterVisibleReceivedShares(received, l.addedKeys),
            networks = networks.associateBy { it.id },
            isRefreshing = l.refreshing,
            isBusy = l.busy,
            addingKey = l.addingKey,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReceivedUiState())

    fun onResume() = refresh(silent = true)

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) local.update { it.copy(refreshing = true) }
            val result = friendRepository.refreshReceived(force = true)
            local.update { it.copy(refreshing = false) }
            if (!silent && result == null) {
                eventChannel.trySend(ReceivedEvent.Message(R.string.received_toast_refresh_error))
            }
        }
    }

    /** Dodaje odebrany bon do portfela i natychmiast usuwa go z widocznej listy oraz odświeża licznik. */
    fun addReceived(share: ReceivedShare, voucherId: String) {
        if (local.value.busy) return
        val key = share.id to voucherId
        viewModelScope.launch {
            local.update { it.copy(busy = true, addingKey = key) }
            when (val r = voucherRepository.addFromShareLink(share.token, voucherId, family = false)) {
                is ApiResult.Success -> {
                    local.update { it.copy(addedKeys = it.addedKeys + key, addingKey = null) }
                    eventChannel.trySend(ReceivedEvent.Message(R.string.friends_toast_voucher_added))
                    friendRepository.refreshReceived(force = true)
                    local.update { it.copy(busy = false) }
                }
                else -> {
                    local.update { it.copy(busy = false, addingKey = null) }
                    if (r is ApiResult.Error &&
                        (r.type == ApiErrorType.ALREADY_ADDED || r.type == ApiErrorType.LINK_INACTIVE)
                    ) {
                        local.update { it.copy(addedKeys = it.addedKeys + key) }
                        friendRepository.refreshReceived(force = true)
                    }
                    report(r)
                }
            }
        }
    }

    private fun report(result: ApiResult<*>) {
        when (result) {
            is ApiResult.Error -> eventChannel.trySend(
                ReceivedEvent.Text(result.message.ifBlank { result.type.defaultMessage }),
            )
            is ApiResult.NetworkError -> eventChannel.trySend(ReceivedEvent.Message(R.string.community_toast_network))
            is ApiResult.Success -> Unit
        }
    }
}

internal fun filterVisibleReceivedShares(
    received: List<ReceivedShare>,
    addedKeys: Set<Pair<String, String>>,
): List<ReceivedShare> = received.mapNotNull { share ->
    val remaining = share.vouchers.filterNot { (share.id to it.id) in addedKeys }
    if (remaining.isEmpty()) null else share.copy(vouchers = remaining)
}
