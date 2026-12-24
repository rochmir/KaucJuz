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

/** 3 -> 4: pola networkId, amountGr, expiry stają się nullable w tabeli vouchers. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vouchers_new` (
                `id` TEXT NOT NULL,
                `networkId` TEXT,
                `amountGr` INTEGER,
                `expiry` TEXT,
                `issueDate` TEXT,
                `code` TEXT,
                `codeType` TEXT,
                `address` TEXT,
                `used` INTEGER NOT NULL,
                `usedAt` INTEGER,
                `deleted` INTEGER NOT NULL,
                `modifiedAt` INTEGER NOT NULL,
                `serverVersion` INTEGER NOT NULL,
                `dirty` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `restorePending` INTEGER NOT NULL,
                `syncError` TEXT,
                `family` INTEGER NOT NULL DEFAULT 0,
                `ownerId` TEXT,
                `ownerName` TEXT,
                `sourceId` TEXT,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `vouchers_new` (
                `id`, `networkId`, `amountGr`, `expiry`, `issueDate`, `code`, `codeType`,
                `address`, `used`, `usedAt`, `deleted`, `modifiedAt`, `serverVersion`,
                `dirty`, `createdAt`, `restorePending`, `syncError`, `family`,
                `ownerId`, `ownerName`, `sourceId`
            )
            SELECT
                `id`, `networkId`, `amountGr`, `expiry`, `issueDate`, `code`, `codeType`,
                `address`, `used`, `usedAt`, `deleted`, `modifiedAt`, `serverVersion`,
                `dirty`, `createdAt`, `restorePending`, `syncError`, `family`,
                `ownerId`, `ownerName`, `sourceId`
            FROM `vouchers`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `vouchers`")
        db.execSQL("ALTER TABLE `vouchers_new` RENAME TO `vouchers`")
    }
}

/** 4 -> 5: liczniki opakowań i „ważny tylko w tej placówce”. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE vouchers ADD COLUMN cans INTEGER")
        db.execSQL("ALTER TABLE vouchers ADD COLUMN bottles INTEGER")
        db.execSQL("ALTER TABLE vouchers ADD COLUMN otherPackages INTEGER")
        db.execSQL("ALTER TABLE vouchers ADD COLUMN storeOnly INTEGER")
    }
}
