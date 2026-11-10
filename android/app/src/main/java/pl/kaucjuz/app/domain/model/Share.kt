package pl.kaucjuz.app.domain.model

data class Share(
    val id: String,
    val url: String,
    val voucherIds: List<String> = emptyList(),
    val createdAt: Long,
    val expiresAt: Long,
    val revoked: Boolean = false
)
