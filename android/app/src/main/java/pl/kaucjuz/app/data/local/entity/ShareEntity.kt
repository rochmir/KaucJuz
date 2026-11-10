package pl.kaucjuz.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shares")
data class ShareEntity(
    @PrimaryKey
    val id: String,
    val url: String,
    val voucherIds: String, // lista identyfikatorów rozdzielona przecinkami
    val createdAt: Long,
    val expiresAt: Long,
    val revoked: Boolean
)
