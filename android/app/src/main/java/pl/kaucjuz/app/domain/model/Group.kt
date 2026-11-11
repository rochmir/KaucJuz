package pl.kaucjuz.app.domain.model

data class GroupMember(
    val id: String,
    val firstName: String,
    val lastName: String,
    val isAdmin: Boolean,
    val joinedAt: Long
)

data class GroupInvite(
    val code: String,
    val url: String,
    val expiresAt: Long
)

data class Group(
    val id: String,
    val name: String,
    val adminId: String,
    val createdAt: Long,
    val members: List<GroupMember>,
    /** Widoczne tylko dla administratora grupy. */
    val invite: GroupInvite?
)

data class GroupInvitePreview(
    val name: String,
    val memberCount: Int,
    val adminName: String,
    val full: Boolean
)
