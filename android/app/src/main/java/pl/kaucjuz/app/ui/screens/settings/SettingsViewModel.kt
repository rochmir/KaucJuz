package pl.kaucjuz.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.AuthRepository
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.data.training.TrainingPhotoPreferences
import pl.kaucjuz.app.data.training.TrainingPhotoQueue
import pl.kaucjuz.app.data.update.UpdatePreferences
import pl.kaucjuz.app.data.update.UpdateRepository
import pl.kaucjuz.app.domain.model.User
import javax.inject.Inject

data class SettingsUiState(
    val showLogoutDialog: Boolean = false,
    val isLoggingOut: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val deletePassword: String = "",
    val deleteError: String? = null,
    val isDeleting: Boolean = false,
    val showTrainingConsent: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    sessionStore: SessionStore,
    private val trainingPreferences: TrainingPhotoPreferences,
    private val trainingQueue: TrainingPhotoQueue,
    private val updatePreferences: UpdatePreferences,
    updateRepository: UpdateRepository,
) : ViewModel() {

    val trainingEnabled: StateFlow<Boolean> = trainingPreferences.enabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val updateNotifications: StateFlow<Boolean> = updatePreferences.notificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    /** Znana nowsza wersja (po sprawdzeniu przy starcie lub ręcznie) - znaczek przy wierszu „Wersja”. */
    val updateAvailable: StateFlow<Boolean> = updateRepository.available
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setUpdateNotifications(enabled: Boolean) {
        viewModelScope.launch { updatePreferences.setNotificationsEnabled(enabled) }
    }

    val trainingWifiOnly: StateFlow<Boolean> = trainingPreferences.wifiOnly
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setTrainingWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch { trainingQueue.setWifiOnly(wifiOnly) }
    }

    fun onTrainingToggle(enable: Boolean) {
        viewModelScope.launch {
            if (enable) {
                if (trainingPreferences.hasConsented()) {
                    trainingPreferences.setEnabled(true)
                } else {
                    _uiState.update { it.copy(showTrainingConsent = true) }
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
            _uiState.update { it.copy(showTrainingConsent = false) }
        }
    }

    fun dismissTrainingConsent() {
        _uiState.update { it.copy(showTrainingConsent = false) }
    }

    val userEmail: StateFlow<String> = sessionStore.session
        .map { it?.email.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), sessionStore.currentSession?.email.orEmpty())

    val userName: StateFlow<String> = authRepository.user
        .map { u: User? -> u?.profile?.let { "${it.firstName} ${it.lastName}".trim() }.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _messageEvent = MutableSharedFlow<String>()
    val messageEvent: SharedFlow<String> = _messageEvent.asSharedFlow()

    fun openLogoutDialog() {
        _uiState.update { it.copy(showLogoutDialog = true) }
    }

    fun dismissLogoutDialog() {
        _uiState.update { it.copy(showLogoutDialog = false) }
    }

    fun confirmLogout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingOut = true) }
            authRepository.logout()
            _uiState.update { it.copy(isLoggingOut = false, showLogoutDialog = false) }
            onLoggedOut()
        }
    }

    fun openDeleteDialog() {
        _uiState.update { it.copy(showDeleteDialog = true, deletePassword = "", deleteError = null) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(showDeleteDialog = false, deletePassword = "", deleteError = null) }
    }

    fun onDeletePasswordChange(pwd: String) {
        _uiState.update { it.copy(deletePassword = pwd, deleteError = null) }
    }

    fun confirmDeleteAccount(onDeleted: () -> Unit) {
        val pwd = _uiState.value.deletePassword
        if (pwd.isBlank()) {
            _uiState.update { it.copy(deleteError = "Podaj hasło, aby potwierdzić usunięcie konta") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, deleteError = null) }
            when (val result = authRepository.deleteAccount(pwd)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isDeleting = false, showDeleteDialog = false) }
                    _messageEvent.emit("Konto zostało usunięte.")
                    onDeleted()
                }
                is ApiResult.Error -> {
                    val msg = when (result.code) {
                        "ZLE_HASLO" -> "Nieprawidłowe hasło."
                        else -> result.message
                    }
                    _uiState.update { it.copy(isDeleting = false, deleteError = msg) }
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isDeleting = false, deleteError = "Brak połączenia z internetem.") }
                }
            }
        }
    }
}
