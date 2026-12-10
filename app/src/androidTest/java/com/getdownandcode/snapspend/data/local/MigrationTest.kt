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
    fun migrate1To3_preservesExpensesAndSupportsDiscountAndRoundOff() {
        val dbName = "$TEST_DB-1-to-3"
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
            3,
            true,
            MIGRATION_1_2,
            MIGRATION_2_3,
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
                discountAmountMinor, roundOffMinor
            ) VALUES (
                1, 21500, 30000, 1026, NULL,
                'TXN-1', '23412', 'Online', 'Donebiryani Mane' || char(10) || 'Grand Total 215.00', 'INR',
                -9500, -26
            )
            """.trimIndent(),
        )
        migratedDb.execSQL(
            """
            INSERT INTO receipt_items (expenseId, name, quantity, amountMinor, position)
            VALUES (1, 'Butter Pepper Chicken', 1, 30000, 0)
            """.trimIndent(),
        )

        migratedDb.query(
            """
            SELECT transactionId, rawText, discountAmountMinor, roundOffMinor
            FROM receipts WHERE expenseId = 1
            """.trimIndent(),
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("TXN-1", cursor.getString(0))
            assertEquals("Donebiryani Mane\nGrand Total 215.00", cursor.getString(1))
            assertEquals(-9500L, cursor.getLong(2))
            assertEquals(-26L, cursor.getLong(3))
        }

        migratedDb.query(
            "SELECT name, quantity, amountMinor FROM receipt_items WHERE expenseId = 1",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Butter Pepper Chicken", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
            assertEquals(30000L, cursor.getLong(2))
        }
    }

    @Test
    fun migrate2To3_preservesExistingReceiptsAndAddsNullDiscountAndRoundOff() {
        val dbName = "$TEST_DB-2-to-3"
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
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            MIGRATION_2_3,
        )

        migratedDb.query(
            "SELECT totalAmountMinor, discountAmountMinor, roundOffMinor FROM receipts WHERE expenseId = 1",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(25000L, cursor.getLong(0))
            assertTrue(cursor.isNull(1))
            assertTrue(cursor.isNull(2))
        }
    }

    private companion object {
        const val TEST_DB = "snapspend-migration-test"
    }
}
