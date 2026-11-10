package pl.kaucjuz.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "networks")
data class NetworkEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val letter: String,
    val color: String, // "#RRGGBB"
    val onlyIssuingStore: Boolean,
    val active: Boolean,
    val order: Int
)
