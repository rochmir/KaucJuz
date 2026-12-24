package pl.kaucjuz.app.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.local.KaucDatabase
import pl.kaucjuz.app.data.local.SyncPreferences
import pl.kaucjuz.app.data.local.dao.VoucherDao
import pl.kaucjuz.app.data.local.entity.VoucherEntity
import pl.kaucjuz.app.data.mapper.isOwnedBy
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.mapper.toEntity
import pl.kaucjuz.app.data.mapper.toSyncDto
import pl.kaucjuz.app.data.recognition.PackageCounts
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.AddSharedVoucherRequest
import pl.kaucjuz.app.data.remote.dto.SyncVouchersRequest
import pl.kaucjuz.app.data.remote.dto.VoucherDto
import pl.kaucjuz.app.data.remote.safeApiCall
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.data.sync.SyncLock
import pl.kaucjuz.app.data.sync.SyncScheduler
import pl.kaucjuz.app.domain.model.CodeKind
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.domain.model.VoucherArchive
import pl.kaucjuz.app.domain.model.isArchived
import pl.kaucjuz.app.util.minuteTicker
import java.time.LocalDate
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

    private val myUserIdFlow = sessionStore.session.map { it?.userId }.distinctUntilChanged()

    private fun myUserId(): String? = sessionStore.currentSession?.userId

    fun observeVouchers(): Flow<List<Voucher>> =
        combine(voucherDao.observeNonDeleted(), myUserIdFlow) { list, me -> list.map { it.toDomain(me) } }

    /** Bony widoczne w portfelu: bez tych, które wykorzystano ponad godzinę temu (odświeżane co minutę). */
    fun observeWalletVouchers(): Flow<List<Voucher>> =
        combine(observeVouchers(), minuteTicker()) { list, now -> list.filterNot { it.isArchived(now) } }
            .distinctUntilChanged()

    /** Archiwum: wykorzystane ponad godzinę temu, najnowsze na górze. */
    fun observeArchive(): Flow<List<Voucher>> =
        combine(observeVouchers(), minuteTicker()) { list, now ->
            list.filter { it.isArchived(now) }.sortedByDescending { it.usedAt ?: 0L }
        }.distinctUntilChanged()

    fun observeVoucher(id: String): Flow<Voucher?> =
        combine(voucherDao.observeById(id), myUserIdFlow) { entity, me -> entity?.toDomain(me) }

    /** Liczba aktywnych (niewykorzystanych, nieprzeterminowanych) bonów danej sieci. */
    suspend fun countActiveByNetwork(networkId: String): Int =
        voucherDao.countActiveByNetwork(networkId, LocalDate.now().toString())

    fun observeActiveCountByNetwork(networkId: String): Flow<Int> =
        voucherDao.observeActiveCountByNetwork(networkId, LocalDate.now().toString())

    suspend fun add(
        networkId: String? = null,
        amountGr: Int? = null,
        expiry: String? = null,
        issueDate: String? = null,
        code: String? = null,
        codeType: String? = null,
        address: String? = null,
        family: Boolean = false,
        packages: PackageCounts = PackageCounts(),
        storeOnly: Boolean? = null
    ): ApiResult<String> {
        val id = UUID.randomUUID().toString().lowercase()
        val now = System.currentTimeMillis()
        val me = myUserId()
        val isAdded = database.withTransaction {
            val count = voucherDao.countOwnNonDeleted(me)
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
                    codeType = codeType?.let { CodeKind.fromApi(it).apiValue },
                    address = address,
                    used = false,
                    usedAt = null,
                    deleted = false,
                    modifiedAt = now,
                    serverVersion = 0L,
                    dirty = true,
                    createdAt = now,
                    restorePending = false,
                    syncError = null,
                    family = family,
                    ownerId = me,
                    cans = packages.cans,
                    bottles = packages.bottles,
                    otherPackages = packages.other,
                    storeOnly = storeOnly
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

    suspend fun update(
        id: String,
        networkId: String? = null,
        amountGr: Int? = null,
        expiry: String? = null,
        issueDate: String? = null,
        code: String? = null,
        codeType: String? = null,
        address: String? = null,
        family: Boolean = false,
        packages: PackageCounts = PackageCounts(),
        storeOnly: Boolean? = null
    ): ApiResult<Unit> {
        val me = myUserId()
        val existing = voucherDao.getById(id) ?: return ApiResult.Error(message = "Nie znaleziono bonu")
        if (!existing.isOwnedBy(me)) {
            return ApiResult.Error(code = "BRAK_UPRAWNIEN", message = "Możesz edytować tylko własne bony")
        }
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            networkId = networkId,
            amountGr = amountGr,
            expiry = expiry,
            issueDate = issueDate,
            code = code,
            codeType = codeType?.let { CodeKind.fromApi(it).apiValue },
            address = address,
            family = family,
            cans = packages.cans,
            bottles = packages.bottles,
            otherPackages = packages.other,
            storeOnly = storeOnly,
            dirty = true,
            modifiedAt = now,
            syncError = null
        )
        voucherDao.upsert(updated)
        syncScheduler.syncNow()
        return ApiResult.Success(Unit)
    }

    /** Oznaczenie „wykorzystany” jest dozwolone także dla bonów rodzinnych innych członków grupy. */
    suspend fun markUsed(id: String, toArchive: Boolean = false): Boolean {
        if (voucherDao.getById(id) == null) return false
        val now = System.currentTimeMillis()
        // „Do archiwum”: cofamy czas użycia o okres karencji, więc bon od razu ląduje w archiwum
        val usedAt = if (toArchive) now - VoucherArchive.HOLD_MS else now
        voucherDao.markUsed(id = id, usedAt = usedAt, modifiedAt = now)
        syncScheduler.syncNow()
        return true
    }

    /** Własne i cudze bony rodzinne (każdy członek grupy); zwraca false, gdy bon nie istnieje. */
    suspend fun restore(id: String): Boolean {
        if (voucherDao.getById(id) == null) return false
        voucherDao.restore(id = id, modifiedAt = System.currentTimeMillis())
        syncScheduler.syncNow()
        return true
    }

    /** Własne bony; cudze tylko gdy [asGroupAdmin] (serwer i tak sprawdza uprawnienie). */
    suspend fun delete(id: String, asGroupAdmin: Boolean = false): Boolean {
        if (!asGroupAdmin && !isOwnVoucher(id)) return false
        if (voucherDao.getById(id) == null) return false
        voucherDao.markDeleted(id = id, modifiedAt = System.currentTimeMillis())
        syncScheduler.syncNow()
        return true
    }

    /** Zmiana „Osobisty / Rodzinny” - tylko właściciel. */
    suspend fun setFamily(id: String, family: Boolean): Boolean {
        if (!isOwnVoucher(id)) return false
        voucherDao.setFamily(id = id, family = family, modifiedAt = System.currentTimeMillis())
        syncScheduler.syncNow()
        return true
    }

    private suspend fun isOwnVoucher(id: String): Boolean =
        voucherDao.getById(id)?.isOwnedBy(myUserId()) == true

    /**
     * Kopia powiązana z linku udostępnienia. Zwraca id nowego bonu.
     * Błędy: LINK_NIEAKTYWNY, NIE_ZNALEZIONO, JUZ_DODANY (patrz [ApiResult.Error.type]).
     */
    suspend fun addFromShareLink(token: String, bonId: String, family: Boolean): ApiResult<String> {
        val newId = UUID.randomUUID().toString().lowercase()
        val result = safeApiCall(json) {
            kaucApi.addSharedVoucher(
                AddSharedVoucherRequest(token = token, bonId = bonId, id = newId, rodzinny = family)
            )
        }
        return when (result) {
            is ApiResult.Success -> {
                val dto = result.data.bon
                if (dto == null) {
                    ApiResult.Error(message = "Brak danych bonu w odpowiedzi serwera")
                } else {
                    val entity = dto.toEntity(dirty = false, createdAt = System.currentTimeMillis())
                        .let { if (it.ownerId == null) it.copy(ownerId = myUserId()) else it }
                    voucherDao.upsert(entity)
                    syncScheduler.syncNow()
                    ApiResult.Success(entity.id)
                }
            }
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** Synchronizacja „po cichu” dla ekranów na pierwszym planie: pomija, gdy synchronizacja już trwa. */
    suspend fun syncQuietly() {
        if (syncLock.mutex.isLocked) return
        try {
            sync()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // ciche
        }
    }

    /** Zapisuje odpowiedź serwera na wysłane bony. */
    private suspend fun applyPushResponse(
        odrzucone: List<String>,
        bony: List<VoucherDto>,
        sentModifiedAt: Map<String, Long>
    ) {
        database.withTransaction {
            if (odrzucone.isNotEmpty()) {
                voucherDao.deleteByIds(odrzucone)
            }
            for (serverVoucher in bony) {
                if (serverVoucher.usuniety) {
                    voucherDao.deleteById(serverVoucher.id)
                    continue
                }
                val local = voucherDao.getById(serverVoucher.id)
                if (local == null) {
                    voucherDao.upsert(serverVoucher.toEntity(dirty = false))
                } else if (local.modifiedAt == sentModifiedAt[serverVoucher.id]) {
                    voucherDao.upsert(serverVoucher.toEntity(dirty = false, createdAt = local.createdAt))
                } else {
                    voucherDao.upsert(
                        local.copy(serverVersion = serverVoucher.wersja ?: local.serverVersion, dirty = true)
                    )
                }
            }
        }
    }

    suspend fun sync(): ApiResult<Unit> = syncLock.mutex.withLock {
        val initialUserId = sessionStore.currentSession?.userId ?: return ApiResult.Success(Unit)

        fun isSessionValid(): Boolean = sessionStore.currentSession?.userId == initialUserId

        var pushError: ApiResult<Unit>? = null

        // (a) push: wyślij dirty (syncError == null) w paczkach po 200 do /bony/sync.
        // Cudze bony (grupa): wykorzystanie i przywrócenie (każdy członek) oraz usunięcie (admin; serwer weryfikuje).
        // kursor 0 = jeszcze bez pełnego pobrania (np. tuż po aktualizacji), więc pustych pól nie czyścimy na serwerze
        val clearMissing = syncPreferences.getCursor() != 0L
        fun dtoFor(e: VoucherEntity) = e.toSyncDto(clearMissing)

        val dirty = voucherDao.getDirty()
            .filter { it.isOwnedBy(initialUserId) || it.used || it.restorePending || it.deleted }
        for (chunk in dirty.chunked(200)) {
            if (!isSessionValid()) return ApiResult.Success(Unit)

            val sentMap = chunk.associate { it.id to it.modifiedAt }
            val chunkResult = safeApiCall(json) {
                kaucApi.syncVouchers(SyncVouchersRequest(bony = chunk.map { dtoFor(it) }))
            }

            when (chunkResult) {
                is ApiResult.Success -> {
                    if (!isSessionValid()) return ApiResult.Success(Unit)
                    applyPushResponse(chunkResult.data.odrzucone, chunkResult.data.bony, sentMap)
                }
                is ApiResult.Error -> {
                    if (chunkResult.httpCode == 400) {
                        // Przy 400 dla paczki wyślij jej bony pojedynczo
                        for (voucher in chunk) {
                            if (!isSessionValid()) return ApiResult.Success(Unit)

                            val singleResult = safeApiCall(json) {
                                kaucApi.syncVouchers(SyncVouchersRequest(bony = listOf(dtoFor(voucher))))
                            }
                            when (singleResult) {
                                is ApiResult.Success -> {
                                    if (!isSessionValid()) return ApiResult.Success(Unit)
                                    applyPushResponse(
                                        singleResult.data.odrzucone,
                                        singleResult.data.bony,
                                        mapOf(voucher.id to voucher.modifiedAt)
                                    )
                                }
                                is ApiResult.Error -> {
                                    if (!isSessionValid()) return ApiResult.Success(Unit)
                                    voucherDao.updateSyncError(voucher.id, singleResult.message)
                                    if (pushError == null) pushError = singleResult
                                }
                                is ApiResult.NetworkError -> {
                                    if (pushError == null) pushError = singleResult
                                }
                            }
                        }
                    } else if (pushError == null) {
                        pushError = chunkResult
                    }
                }
                is ApiResult.NetworkError -> {
                    if (pushError == null) pushError = chunkResult
                }
            }
        }

        // (b) pull: zawsze wykonuj
        if (!isSessionValid()) return ApiResult.Success(Unit)

        val cursor = syncPreferences.getCursor()
        val storedGroupId = syncPreferences.getGroupId()
        var pullResult = safeApiCall(json) { kaucApi.vouchers(od = cursor) }

        // zmiana grupy: usuń cudze bony i pobierz wszystko od początku
        val firstPull = pullResult.getOrNull()
        if (firstPull != null && shouldResetForGroupChange(storedGroupId, firstPull.grupaId)) {
            if (!isSessionValid()) return ApiResult.Success(Unit)
            voucherDao.deleteNotOwnedBy(initialUserId)
            syncPreferences.saveCursor(0L)
            if (cursor != 0L) {
                pullResult = safeApiCall(json) { kaucApi.vouchers(od = 0L) }
            }
        }

        when (pullResult) {
            is ApiResult.Success -> {
                if (!isSessionValid()) return ApiResult.Success(Unit)
                val getResponse = pullResult.data

                database.withTransaction {
                    for (serverVoucher in getResponse.bony) {
                        if (serverVoucher.usuniety) {
                            // także stuby cudzych bonów {id, usuniety:true}
                            voucherDao.deleteById(serverVoucher.id)
                        } else {
                            val local = voucherDao.getById(serverVoucher.id)
                            if (local == null) {
                                voucherDao.upsert(serverVoucher.toEntity(dirty = false))
                            } else if (!local.dirty) {
                                voucherDao.upsert(
                                    serverVoucher.toEntity(dirty = false, createdAt = local.createdAt)
                                )
                            }
                        }
                    }
                }

                if (!isSessionValid()) return ApiResult.Success(Unit)
                syncPreferences.saveCursor(getResponse.wersja)
                syncPreferences.saveGroupId(getResponse.grupaId)
            }
            is ApiResult.Error -> {
                if (pushError == null) pushError = pullResult
            }
            is ApiResult.NetworkError -> {
                if (pushError == null) pushError = pullResult
            }
        }

        return pushError ?: ApiResult.Success(Unit)
    }
}

/** Gdy grupa zwrócona przez serwer różni się od zapamiętanej, trzeba usunąć cudze bony i pobrać wszystko od 0. */
internal fun shouldResetForGroupChange(storedGroupId: String?, serverGroupId: String?): Boolean =
    storedGroupId != serverGroupId
