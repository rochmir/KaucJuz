package pl.kaucjuz.app.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.local.dao.ShareDao
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.mapper.toEntity
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.CreateShareRequest
import pl.kaucjuz.app.data.remote.safeApiCall
import pl.kaucjuz.app.domain.model.Share
import pl.kaucjuz.app.domain.model.SharePreview
import pl.kaucjuz.app.domain.model.ShareRecipient
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShareRepository @Inject constructor(
    private val shareDao: ShareDao,
    private val kaucApi: KaucApi,
    private val json: Json
) {

    fun observe(): Flow<List<Share>> =
        shareDao.observeAll().map { list -> list.map { it.toDomain() } }

    // Odbiorca udostępnienia ("dla: Anna K.") trzymany w pamięci, żeby nie zmieniać schematu Room;
    // uzupełniany przy tworzeniu i każdym odświeżeniu listy z serwera.
    private val _recipients = MutableStateFlow<Map<String, ShareRecipient>>(emptyMap())
    val recipients: StateFlow<Map<String, ShareRecipient>> = _recipients.asStateFlow()

    /** [friendId] != null = udostępnienie przypisane znajomemu (pole `dla`). */
    suspend fun create(voucherIds: List<String>, days: Int, friendId: String? = null): ApiResult<Share> {
        val result = safeApiCall(json) {
            kaucApi.createShare(CreateShareRequest(bony = voucherIds, dni = days, dla = friendId))
        }
        return when (result) {
            is ApiResult.Success -> {
                val shareDto = result.data.udostepnienie
                if (shareDto != null) {
                    val entity = shareDto.toEntity()
                if (entity == null) {
                    return ApiResult.Error(message = "Brak adresu linku w odpowiedzi serwera")
                }
                    shareDao.upsert(entity)
                    shareDto.dla?.let { r -> _recipients.update { it + (shareDto.id to ShareRecipient(r.id, r.imie)) } }
                    ApiResult.Success(entity.toDomain())
                } else {
                    ApiResult.Error(message = "Brak danych udostępnienia w odpowiedzi serwera")
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** Publiczny podgląd linku (bez logowania) do wypełnienia formularza "Dodaj udostępniony bon". */
    suspend fun preview(token: String): ApiResult<SharePreview> {
        val result = safeApiCall(json) { kaucApi.publicShare(token.trim()) }
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(result.data.toDomain())
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun refresh(): ApiResult<List<Share>> {
        val result = safeApiCall(json) {
            kaucApi.shares()
        }
        return when (result) {
            is ApiResult.Success -> {
                val entities = result.data.udostepnienia.mapNotNull { it.toEntity() }
                shareDao.replaceAll(entities)
                _recipients.value = recipientsOf(result.data.udostepnienia)
                ApiResult.Success(entities.map { it.toDomain() })
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** Usuwa jeden bon z udostępnienia (link dalej działa dla pozostałych). */
    suspend fun removeVoucher(shareId: String, voucherId: String): ApiResult<Unit> {
        val result = safeApiCall(json) { kaucApi.removeShareVoucher(shareId, voucherId) }
        return when (result) {
            is ApiResult.Success -> {
                shareDao.getById(shareId)?.let { entity ->
                    val remaining = entity.voucherIds
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && it != voucherId }
                    if (remaining.isEmpty()) {
                        shareDao.upsert(entity.copy(voucherIds = "", revoked = true))
                    } else {
                        shareDao.upsert(entity.copy(voucherIds = remaining.joinToString(",")))
                    }
                }
                refresh()
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun revoke(id: String): ApiResult<Unit> {
        val result = safeApiCall(json) {
            kaucApi.revokeShare(id)
        }
        return when (result) {
            is ApiResult.Success -> {
                shareDao.markRevoked(id)
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }
}

/** Mapa id udostępnienia -> odbiorca (tylko udostępnienia skierowane do znajomego). */
internal fun recipientsOf(shares: List<pl.kaucjuz.app.data.remote.dto.ShareDto>): Map<String, ShareRecipient> =
    shares.mapNotNull { s -> s.dla?.let { s.id to ShareRecipient(it.id, it.imie) } }.toMap()
