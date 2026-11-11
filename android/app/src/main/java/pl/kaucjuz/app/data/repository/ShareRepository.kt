package pl.kaucjuz.app.data.repository

import kotlinx.coroutines.flow.Flow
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

    suspend fun create(voucherIds: List<String>, days: Int): ApiResult<Share> {
        val result = safeApiCall(json) {
            kaucApi.createShare(CreateShareRequest(bony = voucherIds, dni = days))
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
                ApiResult.Success(entities.map { it.toDomain() })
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
