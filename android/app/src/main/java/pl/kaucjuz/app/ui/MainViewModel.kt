package pl.kaucjuz.app.ui

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import pl.kaucjuz.app.data.session.Session
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.ui.navigation.Routes
import javax.inject.Inject

/**
 * ViewModel dla bramki sesji i głównego kontenera aplikacji.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val sessionStore: SessionStore,
) : ViewModel() {

    val session: StateFlow<Session?> = sessionStore.session
    val sessionExpired: SharedFlow<Unit> = sessionStore.sessionExpired

    val startDestination: String
        get() = if (sessionStore.currentSession != null) Routes.WALLET else Routes.LOGIN
}
