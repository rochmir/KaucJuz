package pl.kaucjuz.app.data.mapper

import kotlinx.serialization.json.JsonPrimitive
import pl.kaucjuz.app.data.local.entity.VoucherEntity
import pl.kaucjuz.app.data.remote.dto.SyncVoucherItemDto
import pl.kaucjuz.app.data.remote.dto.VoucherDto
import pl.kaucjuz.app.domain.model.Voucher

/** Bon należy do zalogowanego użytkownika, gdy brak właściciela (stare wpisy) albo to jego id. */
fun VoucherEntity.isOwnedBy(myUserId: String?): Boolean =
    ownerId == null || myUserId == null || ownerId == myUserId

fun VoucherEntity.toDomain(myUserId: String? = null): Voucher = Voucher(
    id = id,
    networkId = networkId,
    amountGr = amountGr,
    expiry = expiry,
    issueDate = issueDate,
    code = code,
    codeType = codeType,
    address = address,
    used = used,
    usedAt = usedAt,
    deleted = deleted,
    modifiedAt = modifiedAt,
    serverVersion = serverVersion,
    dirty = dirty,
    createdAt = createdAt,
    syncError = syncError,
    family = family,
    ownerId = ownerId,
    ownerName = ownerName,
    cans = cans,
    bottles = bottles,
    otherPackages = otherPackages,
    storeOnly = storeOnly,
    sourceId = sourceId,
    isOwn = isOwnedBy(myUserId)
)

fun Voucher.toEntity(): VoucherEntity = VoucherEntity(
    id = id,
    networkId = networkId,
    amountGr = amountGr,
    expiry = expiry,
    issueDate = issueDate,
    code = code,
    codeType = codeType,
    address = address,
    used = used,
    usedAt = usedAt,
    deleted = deleted,
    modifiedAt = modifiedAt,
    serverVersion = serverVersion,
    dirty = dirty,
    createdAt = createdAt,
    restorePending = false,
    syncError = null,
    family = family,
    ownerId = ownerId,
    cans = cans,
    bottles = bottles,
    otherPackages = otherPackages,
    storeOnly = storeOnly,
    ownerName = ownerName,
    sourceId = sourceId
)

fun VoucherDto.toEntity(dirty: Boolean = false, createdAt: Long = zmieniono): VoucherEntity = VoucherEntity(
    id = id,
    networkId = siec,
    amountGr = kwotaGr,
    expiry = termin,
    issueDate = dataWydania,
    code = kod,
    codeType = typKodu,
    address = adres,
    used = uzyty,
    usedAt = uzytyKiedy,
    deleted = usuniety,
    modifiedAt = zmieniono,
    serverVersion = wersja ?: 0L,
    dirty = dirty,
    createdAt = createdAt,
    restorePending = false,
    syncError = null,
    family = rodzinny,
    ownerId = wlasciciel?.id,
    cans = puszki,
    bottles = butelki,
    otherPackages = opakowaniaInne,
    storeOnly = tylkoPlacowka,
    ownerName = wlasciciel?.imie,
    sourceId = zrodloId
)

fun VoucherDto.toDomain(): Voucher = Voucher(
    id = id,
    networkId = siec,
    amountGr = kwotaGr,
    expiry = termin,
    issueDate = dataWydania,
    code = kod,
    codeType = typKodu,
    address = adres,
    used = uzyty,
    usedAt = uzytyKiedy,
    deleted = usuniety,
    modifiedAt = zmieniono,
    serverVersion = wersja ?: 0L,
    dirty = false,
    createdAt = zmieniono,
    family = rodzinny,
    ownerId = wlasciciel?.id,
    cans = puszki,
    bottles = butelki,
    otherPackages = opakowaniaInne,
    storeOnly = tylkoPlacowka,
    ownerName = wlasciciel?.imie,
    sourceId = zrodloId
)

/**
 * [clearMissing] = puste liczniki i flaga idą jako jawny null (serwer: czyści; brak klucza = bez zmian).
 * false przed pierwszym pełnym pobraniem: telefon może jeszcze nie znać wartości ustawionych gdzie indziej.
 */
fun VoucherEntity.toSyncDto(clearMissing: Boolean = true): SyncVoucherItemDto = SyncVoucherItemDto(
    id = id,
    siec = networkId,
    kwotaGr = amountGr,
    termin = expiry,
    dataWydania = issueDate,
    kod = code,
    typKodu = codeType,
    adres = address,
    uzyty = used,
    uzytyKiedy = usedAt,
    usuniety = deleted,
    zmieniono = modifiedAt,
    rodzinny = family,
    przywroc = if (restorePending) true else null,
    puszki = JsonPrimitive(cans).takeIf { clearMissing || cans != null },
    butelki = JsonPrimitive(bottles).takeIf { clearMissing || bottles != null },
    opakowaniaInne = JsonPrimitive(otherPackages).takeIf { clearMissing || otherPackages != null },
    tylkoPlacowka = JsonPrimitive(storeOnly).takeIf { clearMissing || storeOnly != null }
)
