package pl.kaucjuz.app.data.mapper

import pl.kaucjuz.app.data.local.entity.NetworkEntity
import pl.kaucjuz.app.data.remote.dto.NetworkDto
import pl.kaucjuz.app.domain.model.Network

fun NetworkDto.toEntity(orderIndex: Int = 0): NetworkEntity = NetworkEntity(
    id = id,
    name = nazwa,
    letter = litera,
    color = kolor,
    onlyIssuingStore = tylkoPlacowka,
    active = aktywna,
    order = kolejnosc ?: orderIndex
)

fun NetworkEntity.toDomain(): Network = Network(
    id = id,
    name = name,
    letter = letter,
    color = color,
    onlyIssuingStore = onlyIssuingStore,
    active = active,
    order = order
)

fun Network.toEntity(): NetworkEntity = NetworkEntity(
    id = id,
    name = name,
    letter = letter,
    color = color,
    onlyIssuingStore = onlyIssuingStore,
    active = active,
    order = order
)
