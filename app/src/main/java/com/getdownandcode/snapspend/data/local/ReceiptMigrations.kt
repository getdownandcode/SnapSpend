package com.getdownandcode.snapspend.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `receipts` (
                `expenseId` INTEGER NOT NULL,
                `totalAmountMinor` INTEGER,
                `subtotalAmountMinor` INTEGER,
                `taxAmountMinor` INTEGER,
                `tipAmountMinor` INTEGER,
                `transactionId` TEXT,
                `receiptNumber` TEXT,
                `paymentMethod` TEXT,
                `rawText` TEXT NOT NULL,
                `currencyCode` TEXT NOT NULL,
                PRIMARY KEY(`expenseId`),
                FOREIGN KEY(`expenseId`) REFERENCES `expenses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_receipts_expenseId` ON `receipts` (`expenseId`)",
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `receipt_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `expenseId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `quantity` INTEGER,
                `amountMinor` INTEGER NOT NULL,
                `position` INTEGER NOT NULL,
                FOREIGN KEY(`expenseId`) REFERENCES `expenses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_receipt_items_expenseId` ON `receipt_items` (`expenseId`)",
        )
    }
}

val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `discountAmountMinor` INTEGER")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `roundOffMinor` INTEGER")
    }
}
