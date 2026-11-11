package pl.kaucjuz.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import pl.kaucjuz.app.data.local.dao.NetworkDao
import pl.kaucjuz.app.data.local.dao.ShareDao
import pl.kaucjuz.app.data.local.dao.VoucherDao
import pl.kaucjuz.app.data.local.entity.NetworkEntity
import pl.kaucjuz.app.data.local.entity.ShareEntity
import pl.kaucjuz.app.data.local.entity.VoucherEntity

@Database(
    entities = [
        VoucherEntity::class,
        NetworkEntity::class,
        ShareEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class KaucDatabase : RoomDatabase() {

    abstract fun voucherDao(): VoucherDao
    abstract fun networkDao(): NetworkDao
    abstract fun shareDao(): ShareDao

    companion object {
        const val DATABASE_NAME = "kaucjuz.db"
    }
}
