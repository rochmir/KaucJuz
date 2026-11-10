package pl.kaucjuz.app.data.mapper

import pl.kaucjuz.app.data.local.entity.VoucherEntity
import pl.kaucjuz.app.data.remote.dto.SyncVoucherItemDto
import pl.kaucjuz.app.data.remote.dto.VoucherDto
import pl.kaucjuz.app.domain.model.Voucher

fun VoucherEntity.toDomain(): Voucher = Voucher(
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
    syncError = syncError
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
    syncError = null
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
    syncError = null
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
    createdAt = zmieniono
)

fun VoucherEntity.toSyncDto(): SyncVoucherItemDto = SyncVoucherItemDto(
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
    przywroc = if (restorePending) true else null
)
