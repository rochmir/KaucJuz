package pl.kaucjuz.app.data.mapper

import pl.kaucjuz.app.data.remote.dto.PublicShareResponseDto
import pl.kaucjuz.app.domain.model.CodeKind
import pl.kaucjuz.app.domain.model.SharePreview
import pl.kaucjuz.app.domain.model.SharedLinkVoucher

fun PublicShareResponseDto.toDomain() = SharePreview(
    expiresAt = wygasa,
    vouchers = bony.map {
        SharedLinkVoucher(
            id = it.id,
            networkId = it.siec.id,
            networkName = it.siec.nazwa,
            networkLetter = it.siec.litera,
            networkColor = it.siec.kolor,
            amountGr = it.kwotaGr,
            expiry = it.termin,
            code = it.kod,
            codeKind = CodeKind.fromApi(it.typKodu),
            address = it.adres,
            used = it.uzyty,
            usedAt = it.uzytyKiedy
        )
    }
)
