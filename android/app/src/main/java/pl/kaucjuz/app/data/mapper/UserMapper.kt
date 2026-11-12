package pl.kaucjuz.app.data.mapper

import pl.kaucjuz.app.data.remote.dto.ProfileDto
import pl.kaucjuz.app.data.remote.dto.UserDto
import pl.kaucjuz.app.domain.model.Gender
import pl.kaucjuz.app.domain.model.User
import pl.kaucjuz.app.domain.model.UserProfile

fun ProfileDto.toDomain(): UserProfile = UserProfile(
    firstName = imie,
    lastName = nazwisko,
    gender = Gender.fromApi(plec) ?: Gender.UNDISCLOSED,
    birthDate = dataUrodzenia
)

fun UserProfile.toDto(): ProfileDto = ProfileDto(
    imie = firstName.trim(),
    nazwisko = lastName.trim(),
    plec = gender.apiValue,
    dataUrodzenia = birthDate
)

fun UserDto.toDomain(): User = User(
    id = id,
    email = email,
    createdAt = utworzono,
    profile = profil?.toDomain(),
    groupId = grupaId,
    rank = ranga?.takeIf { it.isNotBlank() } ?: "user"
)
