package com.getdownandcode.snapspend.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        "schemas/${SnapSpendDatabase::class.java.canonicalName}",
    )

    @Test
    fun migrate1To4_preservesExpensesAndSupportsDiscountAndRoundOff() {
        val dbName = "$TEST_DB-1-to-4"
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                """
                INSERT INTO expenses (
                    id, amountMinor, currencyCode, merchant, note,
                    occurredAtEpochMillis, createdAtEpochMillis
                ) VALUES (
                    1, 25000, 'INR', 'Blue Tokai', 'Morning coffee',
                    1733641200000, 1733641200000
                )
                """.trimIndent(),
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(
            dbName,
            4,
            true,
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
        )

        migratedDb.query(
            "SELECT id, amountMinor, currencyCode, merchant, note, occurredAtEpochMillis FROM expenses",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1L, cursor.getLong(0))
            assertEquals(25000L, cursor.getLong(1))
            assertEquals("INR", cursor.getString(2))
            assertEquals("Blue Tokai", cursor.getString(3))
            assertEquals("Morning coffee", cursor.getString(4))
            assertEquals(1733641200000L, cursor.getLong(5))
        }

        migratedDb.execSQL("PRAGMA foreign_keys = ON")
        migratedDb.execSQL(
            """
            INSERT INTO receipts (
                expenseId, totalAmountMinor, subtotalAmountMinor, taxAmountMinor, tipAmountMinor,
                transactionId, receiptNumber, paymentMethod, rawText, currencyCode,
                discountAmountMinor, roundOffMinor, merchantAddress, orderNumber,
                serviceChargeMinor, cardLast4
            ) VALUES (
                1, 21500, 30000, 1026, NULL,
                'TXN-1', '23412', 'Online', 'Donebiryani Mane' || char(10) || 'Grand Total 215.00', 'INR',
                -9500, -26, 'MG Road, Bengaluru', 'ORD-9', 500, '1234'
            )
            """.trimIndent(),
        )
        migratedDb.execSQL(
            """
            INSERT INTO receipt_items (
                expenseId, description, quantityMilli, unitPriceMinor, lineTotalMinor, discountMinor, position
            ) VALUES (1, 'Butter Pepper Chicken', 1000, NULL, 30000, NULL, 0)
            """.trimIndent(),
        )

        migratedDb.query(
            """
            SELECT transactionId, rawText, discountAmountMinor, roundOffMinor,
                merchantAddress, orderNumber, serviceChargeMinor, cardLast4
            FROM receipts WHERE expenseId = 1
            """.trimIndent(),
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("TXN-1", cursor.getString(0))
            assertEquals("Donebiryani Mane\nGrand Total 215.00", cursor.getString(1))
            assertEquals(-9500L, cursor.getLong(2))
            assertEquals(-26L, cursor.getLong(3))
            assertEquals("MG Road, Bengaluru", cursor.getString(4))
            assertEquals("ORD-9", cursor.getString(5))
            assertEquals(500L, cursor.getLong(6))
            assertEquals("1234", cursor.getString(7))
        }

        migratedDb.query(
            "SELECT description, quantityMilli, lineTotalMinor FROM receipt_items WHERE expenseId = 1",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Butter Pepper Chicken", cursor.getString(0))
            assertEquals(1000L, cursor.getLong(1))
            assertEquals(30000L, cursor.getLong(2))
        }
    }

    @Test
    fun migrate2To4_preservesExistingReceiptsAndItemsAndAddsNullNewColumns() {
        val dbName = "$TEST_DB-2-to-4"
        helper.createDatabase(dbName, 2).apply {
            execSQL(
                """
                INSERT INTO expenses (
                    id, amountMinor, currencyCode, merchant, note,
                    occurredAtEpochMillis, createdAtEpochMillis
                ) VALUES (
                    1, 25000, 'INR', 'Blue Tokai', NULL,
                    1733641200000, 1733641200000
                )
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO receipts (
                    expenseId, totalAmountMinor, subtotalAmountMinor, taxAmountMinor, tipAmountMinor,
                    transactionId, receiptNumber, paymentMethod, rawText, currencyCode
                ) VALUES (
                    1, 25000, 23810, 1190, NULL,
                    'TXN-1', 'BILL-1', 'UPI', 'Blue Tokai', 'INR'
                )
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO receipt_items (expenseId, name, quantity, amountMinor, position)
                VALUES (1, 'Pour Over', 2, 23810, 0)
                """.trimIndent(),
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(
            dbName,
            4,
            true,
            MIGRATION_2_3,
            MIGRATION_3_4,
        )

        migratedDb.query(
            "SELECT totalAmountMinor, discountAmountMinor, roundOffMinor, orderNumber FROM receipts WHERE expenseId = 1",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(25000L, cursor.getLong(0))
            assertTrue(cursor.isNull(1))
            assertTrue(cursor.isNull(2))
            assertTrue(cursor.isNull(3))
        }

        migratedDb.query(
            "SELECT description, quantityMilli, lineTotalMinor FROM receipt_items WHERE expenseId = 1",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Pour Over", cursor.getString(0))
            assertEquals(2000L, cursor.getLong(1))
            assertEquals(23810L, cursor.getLong(2))
        }
    }

    @Test
    fun migrate1To5_preservesLegacyExpensesWithNullCategoryAndAcceptsCategorizedRows() {
        val dbName = "$TEST_DB-1-to-5"
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                """
                INSERT INTO expenses (
                    id, amountMinor, currencyCode, merchant, note,
                    occurredAtEpochMillis, createdAtEpochMillis
                ) VALUES (
                    1, 25000, 'INR', 'Blue Tokai', 'Legacy coffee',
                    1733641200000, 1733641200000
                )
                """.trimIndent(),
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(
            dbName,
            5,
            true,
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
        )

        migratedDb.query(
            "SELECT id, amountMinor, currencyCode, merchant, note, category FROM expenses WHERE id = 1",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1L, cursor.getLong(0))
            assertEquals(25000L, cursor.getLong(1))
            assertEquals("INR", cursor.getString(2))
            assertEquals("Blue Tokai", cursor.getString(3))
            assertEquals("Legacy coffee", cursor.getString(4))
            assertTrue(cursor.isNull(5))
        }

        migratedDb.execSQL(
            """
            INSERT INTO expenses (
                id, amountMinor, currencyCode, merchant, note,
                occurredAtEpochMillis, createdAtEpochMillis, category
            ) VALUES (
                2, 42000, 'INR', 'Fresh Mart', NULL,
                1733644800000, 1733644800000, 'Groceries'
            )
            """.trimIndent(),
        )

        migratedDb.query("SELECT merchant, category FROM expenses WHERE id = 2").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Fresh Mart", cursor.getString(0))
            assertEquals("Groceries", cursor.getString(1))
        }
    }

    @Test
    fun migrate4To5_preservesExistingExpensesAndSetsCategoryNull() {
        val dbName = "$TEST_DB-4-to-5"
        helper.createDatabase(dbName, 4).apply {
            execSQL(
                """
                INSERT INTO expenses (
                    id, amountMinor, currencyCode, merchant, note,
                    occurredAtEpochMillis, createdAtEpochMillis
                ) VALUES (
                    1, 18000, 'USD', 'Metro Station', 'Commute',
                    1733641200000, 1733641200000
                )
                """.trimIndent(),
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(
            dbName,
            5,
            true,
            MIGRATION_4_5,
        )

        migratedDb.query(
            "SELECT merchant, category FROM expenses WHERE id = 1",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Metro Station", cursor.getString(0))
            assertTrue(cursor.isNull(1))
        }
    }

    private companion object {
        const val TEST_DB = "snapspend-migration-test"
    }
}
