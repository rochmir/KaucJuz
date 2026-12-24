package pl.kaucjuz.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vouchers")
data class VoucherEntity(
    @PrimaryKey
    val id: String,
    val networkId: String?,
    val amountGr: Int?,
    val expiry: String?, // RRRR-MM-DD
    val issueDate: String?,
    val code: String?,
    val codeType: String?,
    val address: String?,
    val used: Boolean,
    val usedAt: Long?,
    val deleted: Boolean,
    val modifiedAt: Long,
    val serverVersion: Long = 0,
    val dirty: Boolean,
    val createdAt: Long,
    val restorePending: Boolean = false,
    val syncError: String? = null,
    @ColumnInfo(defaultValue = "0")
    val family: Boolean = false,
    val ownerId: String? = null,
    val ownerName: String? = null,
    val sourceId: String? = null,
    val cans: Int? = null,
    val bottles: Int? = null,
    val otherPackages: Int? = null,
    val storeOnly: Boolean? = null
)
