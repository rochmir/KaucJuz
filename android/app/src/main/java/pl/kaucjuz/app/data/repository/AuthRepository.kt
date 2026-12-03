package pl.kaucjuz.app.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.local.KaucDatabase
import pl.kaucjuz.app.data.local.SyncPreferences
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.mapper.toDto
import pl.kaucjuz.app.data.notifications.NotificationCenterRepository
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.DeleteAccountRequest
import pl.kaucjuz.app.data.remote.dto.LoginRequest
import pl.kaucjuz.app.data.remote.dto.RegisterRequest
import pl.kaucjuz.app.data.remote.safeApiCall
import pl.kaucjuz.app.data.session.Session
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.data.sync.SyncLock
import pl.kaucjuz.app.data.sync.SyncScheduler
import pl.kaucjuz.app.domain.model.User
import pl.kaucjuz.app.domain.model.UserProfile
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val kaucApi: KaucApi,
    private val sessionStore: SessionStore,
    private val database: KaucDatabase,
    private val syncPreferences: SyncPreferences,
    private val syncScheduler: SyncScheduler,
    private val syncLock: SyncLock,
    private val notificationCenterRepository: dagger.Lazy<NotificationCenterRepository>,
    private val json: Json
) {
    val sessionFlow: StateFlow<Session?> = sessionStore.session

    private val _user = MutableStateFlow<User?>(null)

    /** Ostatnio pobrany profil zalogowanego użytkownika (null: niezalogowany albo jeszcze niepobrany). */
    val user: StateFlow<User?> = _user.asStateFlow()

    /**
     * false = trzeba pokazać ekran "Uzupełnij profil". Do czasu pobrania /ja (np. offline)
     * oraz bez sesji zwraca true, żeby niczego niepotrzebnie nie blokować.
     */
    val profileComplete: Flow<Boolean> = combine(sessionStore.session, _user) { session, user ->
        session == null || user == null || user.profileComplete
    }.distinctUntilChanged()

    /** true, gdy profil jest znany (pobrany z /ja) albo nie ma sesji. */
    val profileKnown: Flow<Boolean> = combine(sessionStore.session, _user) { session, user ->
        session == null || user != null
    }.distinctUntilChanged()

    private val watcherStarted = AtomicBoolean(false)

    fun startSessionWatcher(scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)) {
        if (watcherStarted.compareAndSet(false, true)) {
            scope.launch {
                sessionStore.sessionExpired.collect {
                    clearLocalData()
                }
            }
        }
    }

    private suspend fun clearRoomAndCursor() {
        database.withTransaction {
            database.voucherDao().deleteAll()
            database.networkDao().deleteAll()
            database.shareDao().deleteAll()
        }
        syncPreferences.clearCursor()
    }

    /** Odświeża profil i grupę z GET /ja (wołać przy starcie aplikacji). */
    suspend fun refreshMe(): ApiResult<User> {
        if (sessionStore.currentSession == null) return ApiResult.Error(message = "Brak sesji")
        val userIdBefore = sessionStore.currentSession?.userId
        val result = safeApiCall(json) { kaucApi.me() }
        return when (result) {
            is ApiResult.Success -> {
                val dto = result.data.uzytkownik
                if (dto != null && sessionStore.currentSession?.userId == userIdBefore) {
                    val user = dto.toDomain()
                    _user.value = user
                    ApiResult.Success(user)
                } else {
                    ApiResult.Error(message = "Brak danych użytkownika w odpowiedzi")
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** PUT /ja/profil - uzupełnienie lub zmiana profilu. Błędy m.in. ZA_MLODY. */
    suspend fun updateProfile(profile: UserProfile): ApiResult<User> {
        val result = safeApiCall(json) { kaucApi.updateProfile(profile.toDto()) }
        return when (result) {
            is ApiResult.Success -> {
                val dto = result.data.uzytkownik
                if (dto != null) {
                    val user = dto.toDomain()
                    _user.value = user
                    ApiResult.Success(user)
                } else {
                    ApiResult.Error(message = "Brak danych użytkownika w odpowiedzi")
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun register(email: String, haslo: String, profile: UserProfile? = null): ApiResult<User> {
        val result = safeApiCall(json) {
            val p = profile?.toDto()
            kaucApi.register(
                RegisterRequest(
                    email = email.trim(),
                    haslo = haslo,
                    imie = p?.imie.orEmpty(),
                    nazwisko = p?.nazwisko.orEmpty(),
                    plec = p?.plec.orEmpty(),
                    dataUrodzenia = p?.dataUrodzenia.orEmpty()
                )
            )
        }
        return when (result) {
            is ApiResult.Success -> {
                val data = result.data
                val token = data.token
                val userDto = data.uzytkownik
                if (token != null && userDto != null) {
                    syncScheduler.cancelAll()
                    syncLock.mutex.withLock {
                        clearRoomAndCursor()
                        _user.value = null
                        sessionStore.save(token = token, userId = userDto.id, email = userDto.email)
                    }
                    _user.value = userDto.toDomain()
                    syncScheduler.schedulePeriodic()
                    syncScheduler.syncNow()
                    ApiResult.Success(userDto.toDomain())
                } else {
                    ApiResult.Error(message = "Brak wymaganych danych w odpowiedzi")
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun login(email: String, haslo: String): ApiResult<User> {
        val result = safeApiCall(json) {
            kaucApi.login(LoginRequest(email = email.trim(), haslo = haslo))
        }
        return when (result) {
            is ApiResult.Success -> {
                val data = result.data
                val token = data.token
                val userDto = data.uzytkownik
                if (token != null && userDto != null) {
                    syncScheduler.cancelAll()
                    syncLock.mutex.withLock {
                        clearRoomAndCursor()
                        _user.value = null
                        sessionStore.save(token = token, userId = userDto.id, email = userDto.email)
                    }
                    _user.value = userDto.toDomain()
                    syncScheduler.schedulePeriodic()
                    syncScheduler.syncNow()
                    ApiResult.Success(userDto.toDomain())
                } else {
                    ApiResult.Error(message = "Brak wymaganych danych w odpowiedzi")
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun logout(): ApiResult<Unit> {
        // Wywołanie serwera najlepszym wysiłkiem
        try {
            kaucApi.logout()
        } catch (_: Exception) {
            // Ignoruj błąd serwera/sieci
        }
        clearLocalData()
        return ApiResult.Success(Unit)
    }

    suspend fun deleteAccount(haslo: String): ApiResult<Unit> {
        val result = safeApiCall(json) {
            kaucApi.deleteAccount(DeleteAccountRequest(haslo = haslo))
        }
        return when (result) {
            is ApiResult.Success -> {
                clearLocalData()
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun clearLocalData() {
        val prevUserId = sessionStore.currentSession?.userId
        syncScheduler.cancelAll()
        syncLock.mutex.withLock {
            sessionStore.clear()
            _user.value = null
            clearRoomAndCursor()
            if (prevUserId != null) {
                notificationCenterRepository.get().clearForUser(prevUserId)
            }
        }
    }
}
