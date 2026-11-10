package pl.kaucjuz.app.data.mapper

import pl.kaucjuz.app.data.remote.dto.UserDto
import pl.kaucjuz.app.domain.model.User

fun UserDto.toDomain(): User = User(
    id = id,
    email = email,
    createdAt = utworzono
)
