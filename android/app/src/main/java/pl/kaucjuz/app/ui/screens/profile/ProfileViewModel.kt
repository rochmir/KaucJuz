package pl.kaucjuz.app.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.remote.ApiErrorType
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.AuthRepository
import pl.kaucjuz.app.domain.model.Gender
import java.time.LocalDate
import javax.inject.Inject

data class ProfileUiState(
    val form: ProfileFormState = ProfileFormState(),
    val saving: Boolean = false,
    val initialProfile: pl.kaucjuz.app.domain.model.UserProfile? = null,
)

sealed interface ProfileEvent {
    data object Saved : ProfileEvent
    data object FormInvalid : ProfileEvent
    data object NetworkError : ProfileEvent
    data object TooYoung : ProfileEvent
    data class ServerError(val message: String) : ProfileEvent
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val avatarStore: pl.kaucjuz.app.data.session.AvatarStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            form = ProfileFormState.fromProfile(authRepository.user.value?.profile),
            initialProfile = authRepository.user.value?.profile,
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ProfileEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ProfileEvent> = _events.asSharedFlow()

    private var touched = false

    val avatar = avatarStore.bitmap
    fun setAvatar(uri: android.net.Uri) { viewModelScope.launch { avatarStore.save(uri) } }
    fun removeAvatar() = avatarStore.remove()

    init {
        // Gdy profil nie był jeszcze pobrany, uzupełnij pola po jego pojawieniu się (jeśli użytkownik nic nie wpisał).
        if (authRepository.user.value == null) {
            viewModelScope.launch {
                val user = authRepository.user.filterNotNull().first()
                if (!touched) {
                    _uiState.update {
                        it.copy(
                            form = ProfileFormState.fromProfile(user.profile),
                            initialProfile = user.profile,
                        )
                    }
                } else {
                    _uiState.update { it.copy(initialProfile = user.profile) }
                }
            }
        }
    }

    private fun edit(transform: (ProfileFormState) -> ProfileFormState) {
        touched = true
        _uiState.update { it.copy(form = transform(it.form)) }
    }

    fun onFirstNameChange(value: String) = edit { it.copy(firstName = value, firstNameError = null) }

    fun onLastNameChange(value: String) = edit { it.copy(lastName = value, lastNameError = null) }

    fun onGenderChange(value: Gender) = edit { it.copy(gender = value, genderError = null) }

    fun onBirthDateChange(value: LocalDate) = edit { it.copy(birthDate = value, birthDateError = null) }

    fun logout(onLoggedOut: () -> Unit) {
        if (_uiState.value.saving) return
        viewModelScope.launch {
            authRepository.logout()
            onLoggedOut()
        }
    }

    fun save() {
        if (_uiState.value.saving) return
        val validated = _uiState.value.form.validated()
        _uiState.update { it.copy(form = validated) }
        val profile = validated.toProfileOrNull()
        if (validated.hasErrors || profile == null) {
            _events.tryEmit(ProfileEvent.FormInvalid)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(saving = true) }
            val result = authRepository.updateProfile(profile)
            _uiState.update { it.copy(saving = false) }
            when (result) {
                is ApiResult.Success -> _events.emit(ProfileEvent.Saved)
                is ApiResult.Error -> {
                    if (result.type == ApiErrorType.TOO_YOUNG) {
                        _uiState.update {
                            it.copy(form = it.form.copy(birthDateError = pl.kaucjuz.app.R.string.profile_error_too_young))
                        }
                        _events.emit(ProfileEvent.TooYoung)
                    } else if (result.type == ApiErrorType.PROFILE_LOCKED || result.code == "PROFIL_ZABLOKOWANY" || result.httpCode == 409) {
                        _events.emit(ProfileEvent.ServerError(result.message.ifBlank { "Imienia, daty urodzenia i płci nie można zmienić" }))
                    } else {
                        _events.emit(ProfileEvent.ServerError(result.message))
                    }
                }
                is ApiResult.NetworkError -> _events.emit(ProfileEvent.NetworkError)
            }
        }
    }
}
