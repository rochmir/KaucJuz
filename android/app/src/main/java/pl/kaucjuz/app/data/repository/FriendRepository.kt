package pl.kaucjuz.app.data.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.mapper.sortFriends
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.mapper.toFriendInvite
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.AddFriendRequest
import pl.kaucjuz.app.data.remote.safeApiCall
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.FriendInvite
import pl.kaucjuz.app.domain.model.ReceivedShare
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Znajomi i bony odebrane od znajomych. Stan to pamięciowa kopia ostatnich odpowiedzi serwera
 * (offline = błąd sieci do pokazania jako komunikat). Błędy: [ApiResult.Error.type]
 * (ALREADY_ADDED, LINK_INACTIVE, INVALID_DATA, NOT_FOUND).
 */
@Singleton
class FriendRepository @Inject constructor(
    private val kaucApi: KaucApi,
    private val sessionStore: SessionStore,
    private val json: Json
) {
    private val _friends = MutableStateFlow<List<Friend>>(emptyList())
    val friends: StateFlow<List<Friend>> = _friends.asStateFlow()

    private val _invite = MutableStateFlow<FriendInvite?>(null)
    val invite: StateFlow<FriendInvite?> = _invite.asStateFlow()

    private val _received = MutableStateFlow<List<ReceivedShare>>(emptyList())
    val received: StateFlow<List<ReceivedShare>> = _received.asStateFlow()

    private val announced = mutableSetOf<String>()
    private var lastReceivedCheck = 0L

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            sessionStore.session.map { it?.userId }.distinctUntilChanged().collect {
                _friends.value = emptyList()
                _invite.value = null
                _received.value = emptyList()
                announced.clear()
                lastReceivedCheck = 0L
            }
        }
    }

    private fun currentUserId(): String? = sessionStore.currentSession?.userId

    private val sessionChanged = ApiResult.Error(message = "Sesja zmieniona")

    suspend fun refresh(): ApiResult<List<Friend>> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.friends() }
        if (currentUserId() != uid) return sessionChanged
        return when (result) {
            is ApiResult.Success -> {
                val list = sortFriends(result.data.znajomi.map { it.toDomain() })
                _friends.value = list
                _invite.value = result.data.zaproszenie?.toFriendInvite()
                ApiResult.Success(list)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun createInvite(): ApiResult<FriendInvite> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.createFriendInvite() }
        if (currentUserId() != uid) return sessionChanged
        return when (result) {
            is ApiResult.Success -> {
                val invite = result.data.zaproszenie?.toFriendInvite()
                if (invite == null) {
                    ApiResult.Error(message = "Brak zaproszenia w odpowiedzi serwera")
                } else {
                    _invite.value = invite
                    ApiResult.Success(invite)
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun revokeInvite(): ApiResult<Unit> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.revokeFriendInvite() }
        if (currentUserId() != uid) return sessionChanged
        return when (result) {
            is ApiResult.Success -> {
                _invite.value = null
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** Publiczny podgląd zaproszenia: imię osoby zapraszającej. */
    suspend fun previewInvite(code: String): ApiResult<String> {
        val result = safeApiCall(json) { kaucApi.publicFriend(normalizeFriendCode(code)) }
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(result.data.imie)
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun add(code: String): ApiResult<Friend> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.addFriend(AddFriendRequest(normalizeFriendCode(code))) }
        if (currentUserId() != uid) return sessionChanged
        return when (result) {
            is ApiResult.Success -> {
                val friend = result.data.znajomy?.toDomain()
                if (friend == null) {
                    ApiResult.Error(message = "Brak danych znajomego w odpowiedzi serwera")
                } else {
                    _friends.update { sortFriends(it.filterNot { f -> f.id == friend.id } + friend) }
                    ApiResult.Success(friend)
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun remove(id: String): ApiResult<Unit> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.removeFriend(id) }
        if (currentUserId() != uid) return sessionChanged
        return when (result) {
            is ApiResult.Success -> {
                _friends.update { list -> list.filterNot { it.id == id } }
                _received.update { list -> list.filterNot { it.fromId == id } }
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** Po wysłaniu bonu: znajomy ląduje na początku listy (zgodnie z kolejnością z serwera). */
    fun markSent(friendId: String) {
        val now = System.currentTimeMillis()
        _friends.update { list ->
            sortFriends(list.map { if (it.id == friendId) it.copy(lastSentAt = now) else it })
        }
    }

    /**
     * Pobiera bony odebrane od znajomych. Bez [force] pomija zapytanie, jeśli ostatnie było mniej niż
     * [RECEIVED_MIN_INTERVAL_MS] temu (brak pollingu). Zwraca udostępnienia, o których użytkownik
     * jeszcze nie był informowany (do dyskretnego toastu); null = nie pobrano / błąd.
     */
    suspend fun refreshReceived(force: Boolean = false): List<ReceivedShare>? {
        val now = System.currentTimeMillis()
        if (!force && now - lastReceivedCheck < RECEIVED_MIN_INTERVAL_MS) return null
        val uid = currentUserId() ?: return null
        val result = safeApiCall(json) { kaucApi.receivedShares() }
        if (currentUserId() != uid) return null
        if (result !is ApiResult.Success) return null
        lastReceivedCheck = now
        val list = result.data.odebrane.map { it.toDomain() }
        _received.value = list
        return list.filter { announced.add(it.id) }
    }

    companion object {
        const val RECEIVED_MIN_INTERVAL_MS = 60_000L
    }
}

private const val FRIEND_CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

/** Kod zaproszenia: wielkie litery, tylko znaki alfabetu, 6 znaków. */
fun normalizeFriendCode(raw: String): String =
    raw.uppercase().filter { it in FRIEND_CODE_ALPHABET }.take(6)
