package pl.kaucjuz.app.ui.screens.notifications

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
import pl.kaucjuz.app.data.notifications.AppNotification
import pl.kaucjuz.app.data.notifications.NotificationCenterRepository
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.INVITE_GROUP
import javax.inject.Inject

data class NotificationsUiState(
    val items: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val isRefreshing: Boolean = false,
    val actingInviteId: String? = null,
)

sealed interface NotificationsEvent {
    data class Message(@StringRes val resId: Int) : NotificationsEvent
    data class Text(val text: String) : NotificationsEvent
}

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: NotificationCenterRepository,
) : ViewModel() {

    private data class LocalState(
        val isRefreshing: Boolean = false,
        val actingInviteId: String? = null,
    )

    private val local = MutableStateFlow(LocalState())
    private val eventChannel = Channel<NotificationsEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    val uiState: StateFlow<NotificationsUiState> = combine(
        repository.notifications,
        local,
    ) { items, l ->
        NotificationsUiState(
            items = items,
            unreadCount = items.count { it.unread },
            isRefreshing = l.isRefreshing,
            actingInviteId = l.actingInviteId,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotificationsUiState())

    fun onResume() {
        viewModelScope.launch {
            repository.refresh(force = false)
        }
    }

    fun refresh() {
        viewModelScope.launch {
            local.update { it.copy(isRefreshing = true) }
            val result = try {
                repository.refresh(force = true)
            } finally {
                local.update { it.copy(isRefreshing = false) }
            }
            if (!result.skipped && !result.anySucceeded && result.hadNetworkError) {
                eventChannel.trySend(NotificationsEvent.Message(R.string.notifications_error_network))
            }
        }
    }

    fun markRead(notificationId: String) {
        viewModelScope.launch {
            repository.markRead(notificationId)
        }
    }

    fun markAllRead() {
        val unreadIds = uiState.value.items.filter { it.unread }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllRead(unreadIds)
        }
    }

    fun acceptInvite(inviteId: String, type: String) {
        if (local.value.actingInviteId != null) return
        viewModelScope.launch {
            local.update { it.copy(actingInviteId = inviteId) }
            val result = try {
                repository.acceptInvite(inviteId, type)
            } finally {
                local.update { it.copy(actingInviteId = null) }
            }
            when (result) {
                is ApiResult.Success -> {
                    val resId = if (type == INVITE_GROUP) {
                        R.string.notifications_invite_accepted_group
                    } else {
                        R.string.notifications_invite_accepted_friend
                    }
                    eventChannel.trySend(NotificationsEvent.Message(resId))
                }
                is ApiResult.Error -> {
                    eventChannel.trySend(
                        NotificationsEvent.Text(result.message.ifBlank { result.type.defaultMessage }),
                    )
                }
                is ApiResult.NetworkError -> {
                    eventChannel.trySend(NotificationsEvent.Message(R.string.community_toast_network))
                }
            }
        }
    }

    fun declineInvite(inviteId: String) {
        if (local.value.actingInviteId != null) return
        viewModelScope.launch {
            local.update { it.copy(actingInviteId = inviteId) }
            val result = try {
                repository.declineInvite(inviteId)
            } finally {
                local.update { it.copy(actingInviteId = null) }
            }
            when (result) {
                is ApiResult.Success -> {
                    eventChannel.trySend(NotificationsEvent.Message(R.string.notifications_invite_declined))
                }
                is ApiResult.Error -> {
                    eventChannel.trySend(
                        NotificationsEvent.Text(result.message.ifBlank { result.type.defaultMessage }),
                    )
                }
                is ApiResult.NetworkError -> {
                    eventChannel.trySend(NotificationsEvent.Message(R.string.community_toast_network))
                }
            }
        }
    }
}
