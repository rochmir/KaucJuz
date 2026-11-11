package pl.kaucjuz.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** 2 -> 3: pola grupy rodzinnej i kopii powiązanych w tabeli bonów. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE vouchers ADD COLUMN family INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE vouchers ADD COLUMN ownerId TEXT")
        db.execSQL("ALTER TABLE vouchers ADD COLUMN ownerName TEXT")
        db.execSQL("ALTER TABLE vouchers ADD COLUMN sourceId TEXT")
    }
}
