package pl.kaucjuz.app.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.local.KaucDatabase
import pl.kaucjuz.app.data.local.SyncPreferences
import pl.kaucjuz.app.data.mapper.toDomain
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
    private val json: Json
) {
    val sessionFlow: StateFlow<Session?> = sessionStore.session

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

    suspend fun register(email: String, haslo: String): ApiResult<User> {
        val result = safeApiCall(json) {
            kaucApi.register(RegisterRequest(email = email.trim(), haslo = haslo))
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
                        sessionStore.save(token = token, userId = userDto.id, email = userDto.email)
                    }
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
                        sessionStore.save(token = token, userId = userDto.id, email = userDto.email)
                    }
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
        syncScheduler.cancelAll()
        syncLock.mutex.withLock {
            sessionStore.clear()
            clearRoomAndCursor()
        }
    }
}
