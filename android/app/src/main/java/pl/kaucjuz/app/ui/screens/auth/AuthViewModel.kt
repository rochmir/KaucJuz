package pl.kaucjuz.app.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.ApiErrorType
import pl.kaucjuz.app.data.repository.AuthRepository
import pl.kaucjuz.app.domain.model.Gender
import pl.kaucjuz.app.ui.screens.profile.ProfileFormState
import java.time.LocalDate
import javax.inject.Inject

/**
 * Stan formularza autoryzacji (logowanie / rejestracja).
 */
data class AuthUiState(
    val email: String = "",
    val haslo: String = "",
    val haslo2: String = "",
    val pokazHaslo: Boolean = false,
    val ladowanie: Boolean = false,
    val emailError: String? = null,
    val hasloError: String? = null,
    val haslo2Error: String? = null,
    val bladOgolny: String? = null,
    val profile: ProfileFormState = ProfileFormState(),
)

sealed interface AuthEvent {
    data object Success : AuthEvent
    data class Error(val message: String) : AuthEvent
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AuthEvent>()
    val events: SharedFlow<AuthEvent> = _events.asSharedFlow()

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, emailError = null, bladOgolny = null) }
    }

    fun onHasloChange(haslo: String) {
        _uiState.update { it.copy(haslo = haslo, hasloError = null, bladOgolny = null) }
    }

    fun onHaslo2Change(haslo2: String) {
        _uiState.update { it.copy(haslo2 = haslo2, haslo2Error = null, bladOgolny = null) }
    }

    fun onFirstNameChange(value: String) {
        _uiState.update { it.copy(profile = it.profile.copy(firstName = value, firstNameError = null), bladOgolny = null) }
    }

    fun onLastNameChange(value: String) {
        _uiState.update { it.copy(profile = it.profile.copy(lastName = value, lastNameError = null), bladOgolny = null) }
    }

    fun onGenderChange(value: Gender) {
        _uiState.update { it.copy(profile = it.profile.copy(gender = value, genderError = null), bladOgolny = null) }
    }

    fun onBirthDateChange(value: LocalDate) {
        _uiState.update { it.copy(profile = it.profile.copy(birthDate = value, birthDateError = null), bladOgolny = null) }
    }

    fun togglePokazHaslo() {
        _uiState.update { it.copy(pokazHaslo = !it.pokazHaslo) }
    }

    fun login(onSuccess: (() -> Unit)? = null) {
        val state = _uiState.value
        val emailValid = validateEmail(state.email)
        val hasloValid = validatePassword(state.haslo)

        if (!emailValid || !hasloValid) {
            viewModelScope.launch {
                _events.emit(AuthEvent.Error("Popraw błędy w formularzu"))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(ladowanie = true, bladOgolny = null) }
            val result = authRepository.login(state.email, state.haslo)
            when (result) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(ladowanie = false) }
                    _events.emit(AuthEvent.Success)
                    onSuccess?.invoke()
                }
                is ApiResult.Error -> {
                    val message = mapErrorMessage(result.code, result.message)
                    _uiState.update { it.copy(ladowanie = false, bladOgolny = message) }
                    _events.emit(AuthEvent.Error(message))
                }
                is ApiResult.NetworkError -> {
                    val message = "Brak połączenia z internetem."
                    _uiState.update { it.copy(ladowanie = false, bladOgolny = message) }
                    _events.emit(AuthEvent.Error(message))
                }
            }
        }
    }

    fun register(onSuccess: (() -> Unit)? = null) {
        if (_uiState.value.ladowanie) return
        val state = _uiState.value
        val emailValid = validateEmail(state.email)
        val hasloValid = validatePassword(state.haslo)
        val haslo2Valid = validatePasswordMatch(state.haslo, state.haslo2)
        val validatedProfile = state.profile.validated()
        _uiState.update { it.copy(profile = validatedProfile) }
        val profile = validatedProfile.toProfileOrNull()

        if (!emailValid || !hasloValid || !haslo2Valid || validatedProfile.hasErrors || profile == null) {
            viewModelScope.launch {
                _events.emit(AuthEvent.Error("Popraw błędy w formularzu"))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(ladowanie = true, bladOgolny = null) }
            val result = authRepository.register(state.email, state.haslo, profile)
            when (result) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(ladowanie = false) }
                    _events.emit(AuthEvent.Success)
                    onSuccess?.invoke()
                }
                is ApiResult.Error -> {
                    val tooYoung = result.type == ApiErrorType.TOO_YOUNG
                    val message = if (tooYoung) {
                        "Aplikacja jest dla osób, które ukończyły 13 lat."
                    } else {
                        mapErrorMessage(result.code, result.message)
                    }
                    if (tooYoung) {
                        _uiState.update {
                            it.copy(profile = it.profile.copy(birthDateError = pl.kaucjuz.app.R.string.profile_error_too_young))
                        }
                    }
                    _uiState.update { it.copy(ladowanie = false, bladOgolny = message) }
                    _events.emit(AuthEvent.Error(message))
                }
                is ApiResult.NetworkError -> {
                    val message = "Brak połączenia z internetem."
                    _uiState.update { it.copy(ladowanie = false, bladOgolny = message) }
                    _events.emit(AuthEvent.Error(message))
                }
            }
        }
    }

    private fun validateEmail(email: String): Boolean {
        val trimmed = email.trim()
        val isValid = trimmed.isNotEmpty() && trimmed.contains("@") && trimmed.contains(".") &&
                trimmed.indexOf('@') < trimmed.lastIndexOf('.')
        if (!isValid) {
            _uiState.update { it.copy(emailError = "Podaj prawidłowy adres e-mail (musi zawierać @ i kropkę)") }
        }
        return isValid
    }

    private fun validatePassword(haslo: String): Boolean {
        val isValid = haslo.length >= 8
        if (!isValid) {
            _uiState.update { it.copy(hasloError = "Hasło musi mieć co najmniej 8 znaków") }
        }
        return isValid
    }

    private fun validatePasswordMatch(haslo: String, haslo2: String): Boolean {
        val isValid = haslo == haslo2
        if (!isValid) {
            _uiState.update { it.copy(haslo2Error = "Hasła nie są identyczne") }
        }
        return isValid
    }

    private fun mapErrorMessage(code: String?, serverMessage: String): String {
        return when (code) {
            "ZLE_DANE_LOGOWANIA" -> "Nieprawidłowy e-mail lub hasło."
            "EMAIL_ZAJETY" -> "Konto z tym adresem już istnieje."
            "KONTO_ZABLOKOWANE" -> "To konto jest zablokowane."
            "ZA_DUZO_PROB" -> "Za dużo prób. Spróbuj za chwilę."
            else -> serverMessage
        }
    }
}
