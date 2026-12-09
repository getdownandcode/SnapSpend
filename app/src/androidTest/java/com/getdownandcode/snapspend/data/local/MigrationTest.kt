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
    fun migrate1To2_preservesExpensesAndCreatesReceiptTables() {
        helper.createDatabase(TEST_DB, 1).apply {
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
            TEST_DB,
            2,
            true,
            MIGRATION_1_2,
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
                transactionId, receiptNumber, paymentMethod, rawText, currencyCode
            ) VALUES (
                1, 25000, 23810, 1190, NULL,
                'TXN-1', 'BILL-1', 'UPI', 'Blue Tokai' || char(10) || 'Total 250.00', 'INR'
            )
            """.trimIndent(),
        )
        migratedDb.execSQL(
            """
            INSERT INTO receipt_items (expenseId, name, quantity, amountMinor, position)
            VALUES (1, 'Pour Over', 2, 23810, 0)
            """.trimIndent(),
        )

        migratedDb.query("SELECT transactionId, rawText FROM receipts WHERE expenseId = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("TXN-1", cursor.getString(0))
            assertEquals("Blue Tokai\nTotal 250.00", cursor.getString(1))
        }

        migratedDb.query("SELECT name, quantity, amountMinor FROM receipt_items WHERE expenseId = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Pour Over", cursor.getString(0))
            assertEquals(2, cursor.getInt(1))
            assertEquals(23810L, cursor.getLong(2))
        }
    }

    private companion object {
        const val TEST_DB = "snapspend-migration-test"
    }
}
