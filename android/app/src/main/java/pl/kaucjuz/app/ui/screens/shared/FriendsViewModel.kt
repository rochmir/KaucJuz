package pl.kaucjuz.app.ui.screens.shared

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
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
import pl.kaucjuz.app.data.repository.FriendRepository
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.FriendInvite
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.ReceivedShare
import javax.inject.Inject

sealed interface FriendPreviewState {
    data object Idle : FriendPreviewState
    data object Loading : FriendPreviewState
    data class Ready(val name: String) : FriendPreviewState
    data class Failed(val message: String?) : FriendPreviewState
}

data class FriendsUiState(
    val friends: List<Friend> = emptyList(),
    val invite: FriendInvite? = null,
    val received: List<ReceivedShare> = emptyList(),
    val networks: Map<String, Network> = emptyMap(),
    val isRefreshing: Boolean = false,
    val isBusy: Boolean = false,
    val preview: FriendPreviewState = FriendPreviewState.Idle,
)

sealed interface FriendsEvent {
    data class Message(@StringRes val resId: Int) : FriendsEvent
    data class Text(val text: String) : FriendsEvent
}

@HiltViewModel
class FriendsViewModel @Inject constructor(
    private val friendRepository: FriendRepository,
    private val voucherRepository: VoucherRepository,
    networkRepository: NetworkRepository,
) : ViewModel() {

    private data class Local(
        val refreshing: Boolean = false,
        val busy: Boolean = false,
        val preview: FriendPreviewState = FriendPreviewState.Idle,
    )

    private val local = MutableStateFlow(Local())
    private val eventChannel = Channel<FriendsEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    val uiState: StateFlow<FriendsUiState> = combine(
        friendRepository.friends,
        friendRepository.invite,
        friendRepository.received,
        networkRepository.observe(),
        local,
    ) { friends, invite, received, networks, l ->
        FriendsUiState(
            friends = friends,
            invite = invite,
            received = received,
            networks = networks.associateBy { it.id },
            isRefreshing = l.refreshing,
            isBusy = l.busy,
            preview = l.preview,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FriendsUiState())

    fun onResume() = refresh(silent = true)

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) local.update { it.copy(refreshing = true) }
            val f = friendRepository.refresh()
            friendRepository.refreshReceived(force = true)
            local.update { it.copy(refreshing = false) }
            if (!silent) report(f)
        }
    }

    fun createInvite() = action(R.string.friends_toast_invite_created) { friendRepository.createInvite() }

    fun revokeInvite() = action(R.string.friends_toast_invite_revoked) { friendRepository.revokeInvite() }

    fun remove(id: String) = action(R.string.friends_toast_removed) { friendRepository.remove(id) }

    fun add(code: String, onDone: () -> Unit) =
        action(R.string.friends_toast_added, onDone) { friendRepository.add(code) }

    /** Dodaje odebrany bon do portfela istniejącą ścieżką linku udostępnienia (nowe id lokalnie). */
    fun addReceived(share: ReceivedShare, voucherId: String) {
        if (local.value.busy) return
        viewModelScope.launch {
            local.update { it.copy(busy = true) }
            val r = voucherRepository.addFromShareLink(share.token, voucherId, family = false)
            local.update { it.copy(busy = false) }
            if (r is ApiResult.Success) {
                eventChannel.trySend(FriendsEvent.Message(R.string.friends_toast_voucher_added))
                friendRepository.refreshReceived(force = true)
            } else {
                report(r)
            }
        }
    }

    private var previewJob: Job? = null

    fun previewInvite(code: String) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            local.update { it.copy(preview = FriendPreviewState.Loading) }
            val state = when (val r = friendRepository.previewInvite(code)) {
                is ApiResult.Success -> FriendPreviewState.Ready(r.data)
                is ApiResult.Error -> FriendPreviewState.Failed(r.type.defaultMessage)
                is ApiResult.NetworkError -> FriendPreviewState.Failed(null)
            }
            local.update { it.copy(preview = state) }
        }
    }

    fun clearPreview() {
        previewJob?.cancel()
        local.update { it.copy(preview = FriendPreviewState.Idle) }
    }

    fun toast(@StringRes resId: Int) {
        eventChannel.trySend(FriendsEvent.Message(resId))
    }

    private fun <T> action(
        @StringRes successMessage: Int,
        onDone: () -> Unit = {},
        block: suspend () -> ApiResult<T>,
    ) {
        if (local.value.busy) return
        viewModelScope.launch {
            local.update { it.copy(busy = true) }
            val result = block()
            local.update { it.copy(busy = false) }
            if (result is ApiResult.Success) {
                eventChannel.trySend(FriendsEvent.Message(successMessage))
                onDone()
            } else {
                report(result)
            }
        }
    }

    private fun report(result: ApiResult<*>) {
        when (result) {
            is ApiResult.Error -> eventChannel.trySend(
                FriendsEvent.Text(result.message.ifBlank { result.type.defaultMessage }),
            )
            is ApiResult.NetworkError -> eventChannel.trySend(FriendsEvent.Message(R.string.community_toast_network))
            is ApiResult.Success -> Unit
        }
    }
}
