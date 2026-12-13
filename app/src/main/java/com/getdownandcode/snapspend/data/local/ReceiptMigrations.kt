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

val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `merchantAddress` TEXT")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `merchantPhone` TEXT")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `merchantTaxId` TEXT")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `orderNumber` TEXT")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `tableNumber` TEXT")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `cashier` TEXT")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `serviceChargeMinor` INTEGER")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `cardLast4` TEXT")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `amountTenderedMinor` INTEGER")
        db.execSQL("ALTER TABLE `receipts` ADD COLUMN `changeGivenMinor` INTEGER")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_receipts_transactionId` ON `receipts` (`transactionId`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_receipts_orderNumber` ON `receipts` (`orderNumber`)",
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `tax_lines` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `expenseId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `rateBasisPoints` INTEGER,
                `amountMinor` INTEGER NOT NULL,
                `position` INTEGER NOT NULL,
                FOREIGN KEY(`expenseId`) REFERENCES `expenses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_tax_lines_expenseId` ON `tax_lines` (`expenseId`)",
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `receipt_items_new` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `expenseId` INTEGER NOT NULL,
                `description` TEXT NOT NULL,
                `quantityMilli` INTEGER,
                `unitPriceMinor` INTEGER,
                `lineTotalMinor` INTEGER NOT NULL,
                `discountMinor` INTEGER,
                `position` INTEGER NOT NULL,
                FOREIGN KEY(`expenseId`) REFERENCES `expenses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO `receipt_items_new` (
                `id`, `expenseId`, `description`, `quantityMilli`,
                `unitPriceMinor`, `lineTotalMinor`, `discountMinor`, `position`
            )
            SELECT
                `id`, `expenseId`, `name`,
                CASE WHEN `quantity` IS NULL THEN NULL ELSE `quantity` * 1000 END,
                NULL, `amountMinor`, NULL, `position`
            FROM `receipt_items`
            """.trimIndent(),
        )
        db.execSQL("DROP TABLE `receipt_items`")
        db.execSQL("ALTER TABLE `receipt_items_new` RENAME TO `receipt_items`")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_receipt_items_expenseId` ON `receipt_items` (`expenseId`)",
        )
    }
}

val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `expenses` ADD COLUMN `category` TEXT")
    }
}
