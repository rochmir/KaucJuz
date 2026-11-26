package pl.kaucjuz.app.data.mapper

import pl.kaucjuz.app.data.local.entity.ShareEntity
import pl.kaucjuz.app.data.remote.dto.ShareDto
import pl.kaucjuz.app.domain.model.Share

fun ShareDto.toEntity(): ShareEntity? {
    val link = url ?: return null
    return ShareEntity(
    id = id,
    url = link,
    voucherIds = bony.joinToString(","),
    createdAt = utworzono,
    expiresAt = wygasa,
    revoked = uniewazniono
    )
}

fun ShareEntity.toDomain(): Share = Share(
    id = id,
    url = url,
    voucherIds = if (voucherIds.isBlank()) emptyList() else voucherIds.split(",").map { it.trim() }.filter { it.isNotEmpty() },
    createdAt = createdAt,
    expiresAt = expiresAt,
    revoked = revoked
)

fun ShareDto.toDomain(): Share? {
    val link = url ?: return null
    return Share(
    id = id,
    url = link,
    voucherIds = bony,
    createdAt = utworzono,
    expiresAt = wygasa,
    revoked = uniewazniono
    )
}

fun pl.kaucjuz.app.data.remote.dto.PublicVoucherDto.toDomain(): pl.kaucjuz.app.domain.model.SharedLinkVoucher =
    pl.kaucjuz.app.domain.model.SharedLinkVoucher(
        id = id,
        networkId = siec?.id,
        networkName = siec?.nazwa?.ifBlank { "Brak" } ?: "Brak",
        networkLetter = siec?.litera?.ifBlank { "?" } ?: "?",
        networkColor = siec?.kolor.orEmpty(),
        amountGr = kwotaGr,
        expiry = termin,
        code = kod,
        codeKind = pl.kaucjuz.app.domain.model.CodeKind.fromApi(typKodu),
        address = adres,
        used = uzyty,
        usedAt = uzytyKiedy
    )

fun pl.kaucjuz.app.data.remote.dto.PublicShareResponseDto.toDomain(): pl.kaucjuz.app.domain.model.SharePreview =
    pl.kaucjuz.app.domain.model.SharePreview(
        expiresAt = wygasa,
        vouchers = bony.map { it.toDomain() }
    )
