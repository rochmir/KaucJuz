package pl.kaucjuz.app.data.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.DirectInvitesResponseDto
import pl.kaucjuz.app.data.remote.dto.SendInviteRequest
import pl.kaucjuz.app.data.remote.safeApiCall
import pl.kaucjuz.app.data.session.SessionStore
import javax.inject.Inject
import javax.inject.Singleton

const val INVITE_GROUP = "grupa"
const val INVITE_FRIEND = "znajomy"

/** Zaproszenia w aplikacji: otrzymane (do przyjęcia) i wysłane (oczekujące). Pamięciowa kopia z serwera. */
@Singleton
class InviteRepository @Inject constructor(
    private val kaucApi: KaucApi,
    private val sessionStore: SessionStore,
    private val groupRepository: GroupRepository,
    private val friendRepository: FriendRepository,
    private val voucherRepository: VoucherRepository,
    private val json: Json,
) {
    private val _invites = MutableStateFlow(DirectInvitesResponseDto())
    val invites: StateFlow<DirectInvitesResponseDto> = _invites.asStateFlow()

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            sessionStore.session.map { it?.userId }.distinctUntilChanged().collect {
                _invites.value = DirectInvitesResponseDto()
            }
        }
    }

    suspend fun refresh(): ApiResult<Unit> {
        val uid = sessionStore.currentSession?.userId ?: return ApiResult.Error(message = "Brak sesji")
        val result = safeApiCall(json) { kaucApi.directInvites() }
        if (sessionStore.currentSession?.userId != uid) return ApiResult.Error(message = "Sesja zmieniona")
        return when (result) {
            is ApiResult.Success -> {
                _invites.value = result.data
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** [type] = [INVITE_GROUP] albo [INVITE_FRIEND]. */
    suspend fun send(type: String, userId: String): ApiResult<Unit> =
        call { kaucApi.sendDirectInvite(SendInviteRequest(type, userId)) }

    suspend fun accept(id: String, type: String): ApiResult<Unit> {
        val result = call { kaucApi.acceptDirectInvite(id) }
        if (result is ApiResult.Success) {
            if (type == INVITE_GROUP) {
                groupRepository.refresh()
                voucherRepository.sync()
            } else {
                friendRepository.refresh()
            }
        }
        return result
    }

    /** Odrzucenie otrzymanego albo wycofanie wysłanego. */
    suspend fun delete(id: String): ApiResult<Unit> = call { kaucApi.deleteDirectInvite(id) }

    private suspend fun call(block: suspend () -> Any): ApiResult<Unit> {
        val result = safeApiCall(json) { block() }
        // odświeżenie także po błędzie: nieaktualne zaproszenie ma zniknąć z listy
        if (result !is ApiResult.NetworkError) refresh()
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }
}
