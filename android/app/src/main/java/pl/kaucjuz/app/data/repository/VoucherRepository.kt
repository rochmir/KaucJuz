package pl.kaucjuz.app.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.local.KaucDatabase
import pl.kaucjuz.app.data.local.SyncPreferences
import pl.kaucjuz.app.data.local.dao.VoucherDao
import pl.kaucjuz.app.data.local.entity.VoucherEntity
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.mapper.toEntity
import pl.kaucjuz.app.data.mapper.toSyncDto
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.SyncVouchersRequest
import pl.kaucjuz.app.data.remote.safeApiCall
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.data.sync.SyncLock
import pl.kaucjuz.app.data.sync.SyncScheduler
import pl.kaucjuz.app.domain.model.Voucher
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VoucherRepository @Inject constructor(
    private val voucherDao: VoucherDao,
    private val kaucApi: KaucApi,
    private val syncPreferences: SyncPreferences,
    private val syncScheduler: SyncScheduler,
    private val sessionStore: SessionStore,
    private val syncLock: SyncLock,
    private val database: KaucDatabase,
    private val json: Json
) {

    fun observeVouchers(): Flow<List<Voucher>> =
        voucherDao.observeNonDeleted().map { list -> list.map { it.toDomain() } }

    fun observeVoucher(id: String): Flow<Voucher?> =
        voucherDao.observeById(id).map { it?.toDomain() }

    suspend fun add(
        networkId: String,
        amountGr: Int,
        expiry: String,
        issueDate: String? = null,
        code: String? = null,
        codeType: String? = null,
        address: String? = null
    ): ApiResult<String> {
        val id = UUID.randomUUID().toString().lowercase()
        val now = System.currentTimeMillis()
        val isAdded = database.withTransaction {
            val count = voucherDao.countNonDeleted()
            if (count >= 500) {
                false
            } else {
                val entity = VoucherEntity(
                    id = id,
                    networkId = networkId,
                    amountGr = amountGr,
                    expiry = expiry,
                    issueDate = issueDate,
                    code = code,
                    codeType = codeType,
                    address = address,
                    used = false,
                    usedAt = null,
                    deleted = false,
                    modifiedAt = now,
                    serverVersion = 0L,
                    dirty = true,
                    createdAt = now,
                    restorePending = false,
                    syncError = null
                )
                voucherDao.upsert(entity)
                true
            }
        }
        if (!isAdded) {
            return ApiResult.Error(code = "NIEPOPRAWNE_DANE", message = "Osiągnięto limit 500 aktywnych bonów")
        }
        syncScheduler.syncNow()
        return ApiResult.Success(id)
    }

    suspend fun markUsed(id: String) {
        val now = System.currentTimeMillis()
        voucherDao.markUsed(id = id, usedAt = now, modifiedAt = now)
        syncScheduler.syncNow()
    }

    suspend fun restore(id: String) {
        val now = System.currentTimeMillis()
        voucherDao.restore(id = id, modifiedAt = now)
        syncScheduler.syncNow()
    }

    suspend fun delete(id: String) {
        val now = System.currentTimeMillis()
        voucherDao.markDeleted(id = id, modifiedAt = now)
        syncScheduler.syncNow()
    }

    suspend fun sync(): ApiResult<Unit> = syncLock.mutex.withLock {
        val initialUserId = sessionStore.currentSession?.userId ?: return ApiResult.Success(Unit)

        fun isSessionValid(): Boolean = sessionStore.currentSession?.userId == initialUserId

        var pushError: ApiResult<Unit>? = null

        // (a) push: wyślij dirty (syncError == null) w paczkach po 200 do /bony/sync
        val dirty = voucherDao.getDirty()
        if (dirty.isNotEmpty()) {
            for (chunk in dirty.chunked(200)) {
                if (!isSessionValid()) return ApiResult.Success(Unit)

                val chunkResult = safeApiCall(json) {
                    kaucApi.syncVouchers(SyncVouchersRequest(bony = chunk.map { it.toSyncDto() }))
                }

                when (chunkResult) {
                    is ApiResult.Success -> {
                        if (!isSessionValid()) return ApiResult.Success(Unit)
                        val response = chunkResult.data
                        val sentModifiedAtMap = chunk.associate { it.id to it.modifiedAt }

                        database.withTransaction {
                            if (response.odrzucone.isNotEmpty()) {
                                voucherDao.deleteByIds(response.odrzucone)
                            }

                            for (serverVoucher in response.bony) {
                                if (serverVoucher.usuniety) {
                                    voucherDao.deleteById(serverVoucher.id)
                                } else {
                                    val sentModifiedAt = sentModifiedAtMap[serverVoucher.id]
                                    val local = voucherDao.getById(serverVoucher.id)
                                    if (local != null) {
                                        if (local.modifiedAt == sentModifiedAt) {
                                            voucherDao.upsert(
                                                serverVoucher.toEntity(
                                                    dirty = false,
                                                    createdAt = local.createdAt
                                                )
                                            )
                                        } else {
                                            voucherDao.upsert(
                                                local.copy(
                                                    serverVersion = serverVoucher.wersja ?: local.serverVersion,
                                                    dirty = true
                                                )
                                            )
                                        }
                                    } else {
                                        voucherDao.upsert(serverVoucher.toEntity(dirty = false))
                                    }
                                }
                            }
                        }
                    }
                    is ApiResult.Error -> {
                        if (chunkResult.httpCode == 400) {
                            // Przy 400 dla paczki wyślij jej bony pojedynczo
                            for (voucher in chunk) {
                                if (!isSessionValid()) return ApiResult.Success(Unit)

                                val singleResult = safeApiCall(json) {
                                    kaucApi.syncVouchers(SyncVouchersRequest(bony = listOf(voucher.toSyncDto())))
                                }

                                when (singleResult) {
                                    is ApiResult.Success -> {
                                        if (!isSessionValid()) return ApiResult.Success(Unit)
                                        val response = singleResult.data
                                        database.withTransaction {
                                            if (response.odrzucone.isNotEmpty()) {
                                                voucherDao.deleteByIds(response.odrzucone)
                                            }
                                            for (serverVoucher in response.bony) {
                                                if (serverVoucher.usuniety) {
                                                    voucherDao.deleteById(serverVoucher.id)
                                                } else {
                                                    val local = voucherDao.getById(serverVoucher.id)
                                                    if (local != null) {
                                                        if (local.modifiedAt == voucher.modifiedAt) {
                                                            voucherDao.upsert(
                                                                serverVoucher.toEntity(
                                                                    dirty = false,
                                                                    createdAt = local.createdAt
                                                                )
                                                            )
                                                        } else {
                                                            voucherDao.upsert(
                                                                local.copy(
                                                                    serverVersion = serverVoucher.wersja ?: local.serverVersion,
                                                                    dirty = true
                                                                )
                                                            )
                                                        }
                                                    } else {
                                                        voucherDao.upsert(serverVoucher.toEntity(dirty = false))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    is ApiResult.Error -> {
                                        if (!isSessionValid()) return ApiResult.Success(Unit)
                                        voucherDao.updateSyncError(voucher.id, singleResult.message)
                                        if (pushError == null) {
                                            pushError = singleResult
                                        }
                                    }
                                    is ApiResult.NetworkError -> {
                                        if (pushError == null) {
                                            pushError = singleResult
                                        }
                                    }
                                }
                            }
                        } else {
                            if (pushError == null) {
                                pushError = chunkResult
                            }
                        }
                    }
                    is ApiResult.NetworkError -> {
                        if (pushError == null) {
                            pushError = chunkResult
                        }
                    }
                }
            }
        }

        // (b) pull: zawsze wykonuj
        if (!isSessionValid()) return ApiResult.Success(Unit)

        val cursor = syncPreferences.getCursor()
        val pullResult = safeApiCall(json) {
            kaucApi.vouchers(od = cursor)
        }

        when (pullResult) {
            is ApiResult.Success -> {
                if (!isSessionValid()) return ApiResult.Success(Unit)
                val getResponse = pullResult.data

                database.withTransaction {
                    for (serverVoucher in getResponse.bony) {
                        if (serverVoucher.usuniety) {
                            voucherDao.deleteById(serverVoucher.id)
                        } else {
                            val local = voucherDao.getById(serverVoucher.id)
                            if (local == null) {
                                voucherDao.upsert(serverVoucher.toEntity(dirty = false))
                            } else if (!local.dirty) {
                                voucherDao.upsert(
                                    serverVoucher.toEntity(
                                        dirty = false,
                                        createdAt = local.createdAt
                                    )
                                )
                            }
                        }
                    }
                }

                if (!isSessionValid()) return ApiResult.Success(Unit)
                syncPreferences.saveCursor(getResponse.wersja)
            }
            is ApiResult.Error -> {
                if (pushError == null) {
                    pushError = pullResult
                }
            }
            is ApiResult.NetworkError -> {
                if (pushError == null) {
                    pushError = pullResult
                }
            }
        }

        return pushError ?: ApiResult.Success(Unit)
    }
}
