package pl.kaucjuz.app.data.mapper

import pl.kaucjuz.app.data.remote.dto.GroupDto
import pl.kaucjuz.app.data.remote.dto.GroupInviteDto
import pl.kaucjuz.app.data.remote.dto.GroupMemberDto
import pl.kaucjuz.app.data.remote.dto.GroupPreviewResponseDto
import pl.kaucjuz.app.domain.model.Group
import pl.kaucjuz.app.domain.model.GroupInvite
import pl.kaucjuz.app.domain.model.GroupInvitePreview
import pl.kaucjuz.app.domain.model.GroupMember

fun GroupMemberDto.toDomain() = GroupMember(
    id = id,
    firstName = imie,
    lastName = nazwisko,
    isAdmin = admin,
    joinedAt = dolaczyl
)

fun GroupInviteDto.toDomain() = GroupInvite(code = kod, url = url, expiresAt = wygasa)

fun GroupDto.toDomain() = Group(
    id = id,
    name = nazwa,
    adminId = adminId,
    createdAt = utworzono,
    members = czlonkowie.map { it.toDomain() },
    invite = zaproszenie?.toDomain()
)

fun GroupPreviewResponseDto.toDomain() = GroupInvitePreview(
    name = nazwa,
    memberCount = liczbaCzlonkow,
    adminName = admin,
    full = pelna
)
