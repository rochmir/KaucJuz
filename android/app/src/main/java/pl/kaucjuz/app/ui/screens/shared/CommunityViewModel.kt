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
import pl.kaucjuz.app.data.repository.AuthRepository
import pl.kaucjuz.app.data.repository.GroupRepository
import pl.kaucjuz.app.data.repository.ShareRepository
import pl.kaucjuz.app.data.training.TrainingPhotoPreferences
import pl.kaucjuz.app.data.training.TrainingPhotoQueue
import pl.kaucjuz.app.domain.model.Group
import pl.kaucjuz.app.domain.model.GroupInvitePreview
import pl.kaucjuz.app.domain.model.Share
import javax.inject.Inject

sealed interface InvitePreviewState {
    data object Idle : InvitePreviewState
    data object Loading : InvitePreviewState
    data class Ready(val preview: GroupInvitePreview) : InvitePreviewState
    data class Failed(val message: String?) : InvitePreviewState
}

data class CommunityUiState(
    val userId: String? = null,
    val group: Group? = null,
    val isAdmin: Boolean = false,
    val shares: List<Share> = emptyList(),
    val trainingEnabled: Boolean = false,
    val showTrainingConsent: Boolean = false,
    val isRefreshing: Boolean = false,
    val isBusy: Boolean = false,
    val preview: InvitePreviewState = InvitePreviewState.Idle,
)

sealed interface CommunityEvent {
    data class Message(@StringRes val resId: Int) : CommunityEvent
    data class Text(val text: String) : CommunityEvent
}

@HiltViewModel
class CommunityViewModel @Inject constructor(
    private val groupRepository: GroupRepository,
    private val shareRepository: ShareRepository,
    private val authRepository: AuthRepository,
    private val trainingPreferences: TrainingPhotoPreferences,
    private val trainingQueue: TrainingPhotoQueue,
) : ViewModel() {

    private data class Local(
        val refreshing: Boolean = false,
        val busy: Boolean = false,
        val consent: Boolean = false,
        val preview: InvitePreviewState = InvitePreviewState.Idle,
    )

    private val local = MutableStateFlow(Local())
    private val eventChannel = Channel<CommunityEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    val uiState: StateFlow<CommunityUiState> = combine(
        groupRepository.group,
        shareRepository.observe(),
        trainingPreferences.enabled,
        authRepository.sessionFlow,
        local,
    ) { group, shares, training, session, l ->
        val userId = session?.userId
        CommunityUiState(
            userId = userId,
            group = group,
            isAdmin = userId != null && group?.adminId == userId,
            shares = shares.sortedWith(
                compareBy<Share> { !isActive(it) }.thenByDescending { it.createdAt },
            ),
            trainingEnabled = training,
            showTrainingConsent = l.consent,
            isRefreshing = l.refreshing,
            isBusy = l.busy,
            preview = l.preview,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CommunityUiState())

    fun onResume() {
        refresh(silent = true)
    }

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) local.update { it.copy(refreshing = true) }
            val g = groupRepository.refresh()
            val s = shareRepository.refresh()
            local.update { it.copy(refreshing = false) }
            if (!silent) {
                reportFailure(g)
                if (g !is ApiResult.NetworkError) reportFailure(s)
            }
        }
    }

    // ---- Grupa ----

    fun createGroup(name: String, onDone: () -> Unit) =
        action(R.string.community_toast_group_created, onDone) { groupRepository.create(name) }

    fun rename(name: String, onDone: () -> Unit) =
        action(R.string.community_toast_renamed, onDone) { groupRepository.rename(name) }

    fun join(code: String, onDone: () -> Unit) =
        action(R.string.community_toast_joined, onDone) { groupRepository.join(code) }

    fun leave(onDone: () -> Unit) =
        action(R.string.community_toast_left, onDone) { groupRepository.leave() }

    fun removeMember(memberId: String) =
        action(R.string.community_toast_member_removed) { groupRepository.removeMember(memberId) }

    fun transferAdmin(memberId: String) =
        action(R.string.community_toast_admin_transferred) { groupRepository.transferAdmin(memberId) }

    fun createInvite() =
        action(R.string.community_toast_invite_created) { groupRepository.createInvite() }

    fun revokeInvite() =
        action(R.string.community_toast_invite_revoked) { groupRepository.revokeInvite() }

    private var previewJob: Job? = null

    fun previewInvite(code: String) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            local.update { it.copy(preview = InvitePreviewState.Loading) }
            val state = when (val r = groupRepository.previewInvite(code)) {
                is ApiResult.Success -> InvitePreviewState.Ready(r.data)
                is ApiResult.Error -> InvitePreviewState.Failed(r.type.defaultMessage)
                is ApiResult.NetworkError -> InvitePreviewState.Failed(null)
            }
            local.update { it.copy(preview = state) }
        }
    }

    fun clearPreview() {
        previewJob?.cancel()
        local.update { it.copy(preview = InvitePreviewState.Idle) }
    }

    // ---- Linki ----

    fun revokeShare(id: String) =
        action(R.string.community_toast_link_revoked) { shareRepository.revoke(id) }

    // ---- Nauka ----

    fun onTrainingToggle(enable: Boolean) {
        viewModelScope.launch {
            if (enable) {
                if (trainingPreferences.hasConsented()) {
                    trainingPreferences.setEnabled(true)
                } else {
                    local.update { it.copy(consent = true) }
                }
            } else {
                trainingPreferences.setEnabled(false)
                trainingQueue.clear()
            }
        }
    }

    fun confirmTrainingConsent() {
        viewModelScope.launch {
            trainingPreferences.setEnabled(true)
            local.update { it.copy(consent = false) }
        }
    }

    fun dismissTrainingConsent() {
        local.update { it.copy(consent = false) }
    }

    fun toast(@StringRes resId: Int) {
        eventChannel.trySend(CommunityEvent.Message(resId))
    }

    // ---- wspolne ----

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
                eventChannel.trySend(CommunityEvent.Message(successMessage))
                onDone()
            } else {
                reportFailure(result)
            }
        }
    }

    private fun reportFailure(result: ApiResult<*>) {
        when (result) {
            is ApiResult.Error -> eventChannel.trySend(
                CommunityEvent.Text(result.message.ifBlank { result.type.defaultMessage }),
            )
            is ApiResult.NetworkError -> eventChannel.trySend(CommunityEvent.Message(R.string.community_toast_network))
            is ApiResult.Success -> Unit
        }
    }

    private fun isActive(s: Share) = !s.revoked && s.expiresAt > System.currentTimeMillis()
}
