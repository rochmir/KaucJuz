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
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.notifications.NotificationCenterRepository
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.GroupDto
import pl.kaucjuz.app.data.remote.dto.GroupNameRequest
import pl.kaucjuz.app.data.remote.dto.JoinGroupRequest
import pl.kaucjuz.app.data.remote.dto.TransferAdminRequest
import pl.kaucjuz.app.data.remote.safeApiCall
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.data.sync.SyncScheduler
import pl.kaucjuz.app.domain.model.Group
import pl.kaucjuz.app.domain.model.GroupInvite
import pl.kaucjuz.app.domain.model.GroupInvitePreview
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Grupa rodzinna. [group] to pamięciowa kopia ostatniej odpowiedzi serwera (null = brak grupy
 * albo jeszcze nie pobrano); odświeżaj przez [refresh]. Błędy: patrz [ApiResult.Error.type]
 * (JUZ_W_GRUPIE, GRUPA_PELNA, LINK_NIEAKTYWNY, BRAK_UPRAWNIEN, NIE_ZNALEZIONO).
 */
@Singleton
class GroupRepository @Inject constructor(
    private val kaucApi: KaucApi,
    private val sessionStore: SessionStore,
    private val voucherRepository: VoucherRepository,
    private val syncScheduler: SyncScheduler,
    private val notificationCenterRepository: dagger.Lazy<NotificationCenterRepository>,
    private val json: Json
) {
    private val _group = MutableStateFlow<Group?>(null)
    val group: StateFlow<Group?> = _group.asStateFlow()

    init {
        // zmiana/wylogowanie konta czyści pamięciową kopię grupy
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            sessionStore.session.map { it?.userId }.distinctUntilChanged().collect {
                _group.value = null
            }
        }
    }

    fun observeGroup(): StateFlow<Group?> = group

    /** Czy podany użytkownik jest administratorem bieżącej grupy. */
    fun isAdmin(userId: String?): Boolean = userId != null && _group.value?.adminId == userId

    private fun currentUserId(): String? = sessionStore.currentSession?.userId

    suspend fun refresh(): ApiResult<Group?> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.group() }
        if (currentUserId() != uid) return ApiResult.Error(message = "Sesja zmieniona")
        return when (result) {
            is ApiResult.Success -> {
                val group = result.data.grupa?.toDomain()
                _group.value = group
                ApiResult.Success(group)
            }
            is ApiResult.Error -> {
                if (result.type == pl.kaucjuz.app.data.remote.ApiErrorType.NOT_FOUND) _group.value = null
                result
            }
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun create(name: String): ApiResult<Group> =
        groupCall(syncAfter = true) { kaucApi.createGroup(GroupNameRequest(name.trim())).grupa }

    suspend fun rename(name: String): ApiResult<Group> =
        groupCall { kaucApi.renameGroup(GroupNameRequest(name.trim())).grupa }

    /** Generuje nowy kod zaproszenia (stary przestaje działać). Tylko admin. */
    suspend fun createInvite(): ApiResult<GroupInvite> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.createInvite() }
        if (currentUserId() != uid) return ApiResult.Error(message = "Sesja zmieniona")
        return when (result) {
            is ApiResult.Success -> {
                val invite = result.data.zaproszenie?.toDomain()
                if (invite == null) {
                    ApiResult.Error(message = "Brak zaproszenia w odpowiedzi serwera")
                } else {
                    _group.update { it?.copy(invite = invite) }
                    ApiResult.Success(invite)
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun revokeInvite(): ApiResult<Unit> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.revokeInvite() }
        if (currentUserId() != uid) return ApiResult.Error(message = "Sesja zmieniona")
        return when (result) {
            is ApiResult.Success -> {
                _group.update { it?.copy(invite = null) }
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** Publiczny podgląd zaproszenia (bez logowania): nazwa grupy, liczba osób, admin, czy pełna. */
    suspend fun previewInvite(code: String): ApiResult<GroupInvitePreview> {
        val result = safeApiCall(json) { kaucApi.publicGroup(normalizeCode(code)) }
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(result.data.toDomain())
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun join(code: String): ApiResult<Group> =
        groupCall(syncAfter = true) { kaucApi.joinGroup(JoinGroupRequest(normalizeCode(code))).grupa }

    suspend fun leave(): ApiResult<Unit> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.leaveGroup() }
        if (currentUserId() != uid) return ApiResult.Error(message = "Sesja zmieniona")
        return when (result) {
            is ApiResult.Success -> {
                _group.value = null
                notificationCenterRepository.get().onLeftGroup()
                resyncVouchers()
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun removeMember(memberId: String): ApiResult<Unit> {
        val uid = currentUserId()
        val result = safeApiCall(json) { kaucApi.removeMember(memberId) }
        if (currentUserId() != uid) return ApiResult.Error(message = "Sesja zmieniona")
        return when (result) {
            is ApiResult.Success -> {
                _group.update { g -> g?.copy(members = g.members.filterNot { it.id == memberId }) }
                // pełny stan z serwera
                refresh()
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun transferAdmin(memberId: String): ApiResult<Group> =
        groupCall { kaucApi.transferAdmin(TransferAdminRequest(memberId)).grupa }

    private suspend fun groupCall(
        syncAfter: Boolean = false,
        call: suspend () -> GroupDto?
    ): ApiResult<Group> {
        val uid = currentUserId()
        val result = safeApiCall(json) { call() }
        if (currentUserId() != uid) return ApiResult.Error(message = "Sesja zmieniona")
        return when (result) {
            is ApiResult.Success -> {
                val group = result.data?.toDomain()
                if (group == null) {
                    ApiResult.Error(message = "Brak danych grupy w odpowiedzi serwera")
                } else {
                    _group.value = group
                    if (syncAfter) resyncVouchers()
                    ApiResult.Success(group)
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** Zmiana członkostwa zmienia zestaw widocznych bonów: synchronizacja wykryje nowe grupaId. */
    private suspend fun resyncVouchers() {
        val result = voucherRepository.sync()
        if (result is ApiResult.NetworkError) syncScheduler.syncNow()
    }

    private fun normalizeCode(code: String): String = code.trim().uppercase()
}
