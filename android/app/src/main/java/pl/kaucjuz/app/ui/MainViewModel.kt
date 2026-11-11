package pl.kaucjuz.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.repository.AuthRepository
import pl.kaucjuz.app.data.session.Session
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.ui.navigation.PendingLink
import pl.kaucjuz.app.ui.navigation.Routes
import pl.kaucjuz.app.ui.navigation.parseDeepLink
import javax.inject.Inject

/**
 * ViewModel dla bramki sesji i głównego kontenera aplikacji.
 * Trzyma też oczekujący deep link (przeżywa zmianę konfiguracji; konsumowany jednorazowo).
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val sessionStore: SessionStore,
    private val authRepository: AuthRepository,
) : ViewModel() {

    val session: StateFlow<Session?> = sessionStore.session
    val sessionExpired: SharedFlow<Unit> = sessionStore.sessionExpired

    /** false = trzeba uzupełnić profil (domyślnie true, żeby niczego nie blokować). */
    val profileComplete: StateFlow<Boolean> = authRepository.profileComplete
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val profileKnown: StateFlow<Boolean> = authRepository.profileKnown
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _pendingLink = MutableStateFlow<PendingLink?>(null)
    val pendingLink: StateFlow<PendingLink?> = _pendingLink.asStateFlow()

    val startDestination: String
        get() = if (sessionStore.currentSession != null) Routes.WALLET else Routes.LOGIN

    init {
        // Odświeżenie profilu/grupy przy starcie i po każdym zalogowaniu (zmiana użytkownika).
        viewModelScope.launch {
            sessionStore.session
                .map { it?.userId }
                .distinctUntilChanged()
                .collect { userId -> if (userId != null) authRepository.refreshMe() }
        }
    }

    fun onLink(uri: Uri?) {
        parseDeepLink(uri)?.let { _pendingLink.value = it }
    }

    /** Zwraca i czyści oczekujący link. */
    fun consumePendingLink(): PendingLink? {
        val link = _pendingLink.value
        _pendingLink.value = null
        return link
    }
}
