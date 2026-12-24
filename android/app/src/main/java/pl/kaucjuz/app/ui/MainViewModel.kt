package pl.kaucjuz.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.repository.AuthRepository
import pl.kaucjuz.app.data.repository.FriendRepository
import pl.kaucjuz.app.data.session.Session
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.data.training.TrainingPhotoPreferences
import pl.kaucjuz.app.data.update.UpdateCheck
import pl.kaucjuz.app.data.update.UpdatePreferences
import pl.kaucjuz.app.data.update.UpdateRepository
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
    private val updateRepository: UpdateRepository,
    private val updatePreferences: UpdatePreferences,
    private val friendRepository: FriendRepository,
    private val trainingPreferences: TrainingPhotoPreferences,
) : ViewModel() {

    /** Dyskretna informacja o nowej wersji przy starcie (critical = bez aktualizacji część funkcji sieciowych przestanie działać). */
    data class UpdateBanner(val versionName: String, val critical: Boolean)

    private val updateChannel = Channel<UpdateBanner>(Channel.BUFFERED)
    val updateBanners = updateChannel.receiveAsFlow()

    private val receivedChannel = Channel<String>(Channel.BUFFERED)

    /** Imiona znajomych, od których pojawił się nowy bon (do dyskretnego toastu). */
    val receivedFrom = receivedChannel.receiveAsFlow()

    /** Sprawdza bony odebrane od znajomych (ograniczone czasowo w repozytorium, bez pollingu). */
    fun checkReceived() {
        if (sessionStore.currentSession == null) return
        viewModelScope.launch {
            friendRepository.refreshReceived()?.forEach { receivedChannel.trySend(it.fromName) }
        }
    }

    val session: StateFlow<Session?> = sessionStore.session
    val sessionExpired: SharedFlow<Unit> = sessionStore.sessionExpired

    /** false = trzeba uzupełnić profil (domyślnie true, żeby niczego nie blokować). */
    val profileComplete: StateFlow<Boolean> = authRepository.profileComplete
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val profileKnown: StateFlow<Boolean> = authRepository.profileKnown
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Zmieniła się treść zgody na zdjęcia do nauki, a użytkownik miał je włączone. */
    val needsNewTrainingConsent: StateFlow<Boolean> = trainingPreferences.needsNewConsent
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun answerTrainingConsent(agreed: Boolean) {
        viewModelScope.launch { trainingPreferences.setEnabled(agreed) }
    }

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

    init {
        // Sprawdzenie wersji przy starcie (najwyżej co kilka godzin); baner dopiero, gdy użytkownik jest zalogowany.
        viewModelScope.launch {
            val result = updateRepository.check(force = false)
            if (result is UpdateCheck.Available && updatePreferences.isNotificationsEnabled()) {
                sessionStore.session.first { it != null }
                updateChannel.trySend(UpdateBanner(result.release.name, result.release.critical))
            }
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
