package pl.kaucjuz.app.domain.model

enum class Gender(val apiValue: String) {
    FEMALE("K"),
    MALE("M"),
    OTHER("I"),
    UNDISCLOSED("N");

    companion object {
        fun fromApi(value: String?): Gender? = entries.firstOrNull { it.apiValue == value?.trim()?.uppercase() }
    }
}

data class UserProfile(
    val firstName: String,
    val lastName: String,
    val gender: Gender,
    val birthDate: String // RRRR-MM-DD
)

data class User(
    val id: String,
    val email: String,
    val createdAt: Long,
    val profile: UserProfile? = null,
    val groupId: String? = null
) {
    val profileComplete: Boolean get() = profile != null
}
