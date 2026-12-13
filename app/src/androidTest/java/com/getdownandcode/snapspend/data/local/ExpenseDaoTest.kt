package com.getdownandcode.snapspend.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.getdownandcode.snapspend.data.repository.RoomExpenseRepository
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseDaoTest {

    private lateinit var database: SnapSpendDatabase
    private lateinit var dao: ExpenseDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SnapSpendDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.expenseDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertAndUpdateWithReceipt_updatesExpenseAndReceiptTotalWhilePreservingItemsAndCreatedAt() =
        runTest {
            val createdAt = 1765350200000L
            val occurredAt = 1765350120000L
            val expenseId = dao.insertWithReceipt(
                expense = ExpenseEntity(
                    amountMinor = 21500L,
                    currencyCode = "INR",
                    merchant = "Total Qty: 1 Total Sub 300.00",
                    note = "Initial note",
                    occurredAtEpochMillis = occurredAt,
                    createdAtEpochMillis = createdAt,
                ),
                receipt = ReceiptEntity(
                    expenseId = 0L,
                    totalAmountMinor = 21500L,
                    subtotalAmountMinor = 30000L,
                    taxAmountMinor = 1026L,
                    tipAmountMinor = null,
                    transactionId = "TXN-1",
                    receiptNumber = "23412",
                    paymentMethod = "Online",
                    rawText = "Donebiryani Mane\nGrand Total 215.00",
                    currencyCode = "INR",
                    discountAmountMinor = -9500L,
                    roundOffMinor = -26L,
                ),
                items = listOf(
                    ReceiptItemEntity(
                        expenseId = 0L,
                        description = "Butter Garlic Pepper Chicken",
                        quantityMilli = 1000L,
                        unitPriceMinor = null,
                        lineTotalMinor = 30000L,
                        discountMinor = null,
                        position = 0,
                    ),
                ),
                taxLines = listOf(
                    TaxLineEntity(
                        expenseId = 0L,
                        name = "CGST",
                        rateBasisPoints = 250,
                        amountMinor = 513L,
                        position = 0,
                    ),
                    TaxLineEntity(
                        expenseId = 0L,
                        name = "SGST",
                        rateBasisPoints = 250,
                        amountMinor = 513L,
                        position = 1,
                    ),
                ),
            )

            assertEquals(createdAt, dao.createdAtById(expenseId))

            val inserted = dao.observeById(expenseId).first()
            assertNotNull(inserted)

            dao.updateWithReceipt(
                expense = inserted!!.expense.copy(
                    amountMinor = 25000L,
                    merchant = "Donebiryani Mane",
                    note = "Corrected merchant and total",
                ),
                receipt = inserted.receipt!!.receipt.copy(totalAmountMinor = 25000L),
            )

            val updated = dao.observeById(expenseId).first()!!
            assertEquals(25000L, updated.expense.amountMinor)
            assertEquals("Donebiryani Mane", updated.expense.merchant)
            assertEquals("Corrected merchant and total", updated.expense.note)
            assertEquals(createdAt, updated.expense.createdAtEpochMillis)
            assertEquals(25000L, updated.receipt?.receipt?.totalAmountMinor)
            assertEquals(30000L, updated.receipt?.receipt?.subtotalAmountMinor)
            assertEquals(1026L, updated.receipt?.receipt?.taxAmountMinor)
            assertEquals(-9500L, updated.receipt?.receipt?.discountAmountMinor)
            assertEquals(-26L, updated.receipt?.receipt?.roundOffMinor)
            assertEquals(1, updated.receipt?.items?.size)
            assertEquals("Butter Garlic Pepper Chicken", updated.receipt?.items?.single()?.description)
            assertEquals(2, updated.receipt?.taxLines?.size)
            assertEquals(513L, updated.receipt?.taxLines?.firstOrNull()?.amountMinor)
        }

    @Test
    fun deleteById_cascadesToReceiptsAndItemsAndLeavesAllTablesEmpty() = runTest {
        val expenseId = dao.insertWithReceipt(
            expense = ExpenseEntity(
                amountMinor = 21500L,
                currencyCode = "INR",
                merchant = "Donebiryani Mane",
                note = null,
                occurredAtEpochMillis = 1765350120000L,
                createdAtEpochMillis = 1765350200000L,
            ),
            receipt = ReceiptEntity(
                expenseId = 0L,
                totalAmountMinor = 21500L,
                subtotalAmountMinor = 30000L,
                taxAmountMinor = 1026L,
                tipAmountMinor = null,
                transactionId = null,
                receiptNumber = "23412",
                paymentMethod = "Online",
                rawText = "Donebiryani Mane",
                currencyCode = "INR",
            ),
            items = listOf(
                ReceiptItemEntity(
                    expenseId = 0L,
                    description = "Butter Pepper Chicken",
                    quantityMilli = 1000L,
                    unitPriceMinor = null,
                    lineTotalMinor = 30000L,
                    discountMinor = null,
                    position = 0,
                ),
            ),
            taxLines = listOf(
                TaxLineEntity(
                    expenseId = 0L,
                    name = "CGST",
                    rateBasisPoints = 250,
                    amountMinor = 513L,
                    position = 0,
                ),
            ),
        )

        assertEquals(1, dao.observeAllWithReceipts().first().size)
        assertEquals(1L, queryRowCount("expenses"))
        assertEquals(1L, queryRowCount("receipts"))
        assertEquals(1L, queryRowCount("receipt_items"))
        assertEquals(1L, queryRowCount("tax_lines"))

        dao.deleteById(expenseId)

        assertTrue(dao.observeAllWithReceipts().first().isEmpty())
        assertNull(dao.observeById(expenseId).first())
        assertNull(dao.createdAtById(expenseId))
        assertEquals(0L, queryRowCount("expenses"))
        assertEquals(0L, queryRowCount("receipts"))
        assertEquals(0L, queryRowCount("receipt_items"))
        assertEquals(0L, queryRowCount("tax_lines"))
    }

    @Test
    fun roomRepositoryUpdateExpense_preservesCreatedAtAndSyncsReceiptTotal_andDeleteCascades() =
        runTest {
            val repository = RoomExpenseRepository(dao)
            val occurredAt = Instant.parse("2026-12-10T06:52:00Z")
            val expenseId = repository.addExpense(
                NewExpense(
                    amountMinor = 21500L,
                    currencyCode = "INR",
                    merchant = "Wrong Header",
                    note = "Initial",
                    occurredAt = occurredAt,
                    receipt = ReceiptDetails(
                        merchant = "Wrong Header",
                        totalAmountMinor = 21500L,
                        subtotalAmountMinor = 30000L,
                        taxAmountMinor = 1026L,
                        tipAmountMinor = null,
                        transactionId = "TXN-1",
                        receiptNumber = "23412",
                        paymentMethod = "Online",
                        occurredAt = occurredAt,
                        currencyCode = "INR",
                        items = listOf(
                            ReceiptLineItem(
                                description = "Butter Pepper Chicken",
                                quantityMilli = 1000L,
                                lineTotalMinor = 30000L,
                            ),
                        ),
                        rawOcrText = "Donebiryani Mane",
                        discountAmountMinor = -9500L,
                        roundOffMinor = -26L,
                    ),
                ),
            )
            val originalCreatedAt = dao.createdAtById(expenseId)
            assertNotNull(originalCreatedAt)

            val loaded = repository.observeExpense(expenseId).first()!!
            repository.updateExpense(
                loaded.copy(
                    amountMinor = 24000L,
                    merchant = "Donebiryani Mane",
                    note = "Edited note",
                ),
            )

            assertEquals(originalCreatedAt, dao.createdAtById(expenseId))
            val updated = repository.observeExpense(expenseId).first()!!
            assertEquals(24000L, updated.amountMinor)
            assertEquals("Donebiryani Mane", updated.merchant)
            assertEquals("Edited note", updated.note)
            assertEquals(24000L, updated.receipt?.totalAmountMinor)
            assertEquals(1, updated.receipt?.items?.size)

            repository.deleteExpense(expenseId)
            assertTrue(repository.observeExpenses().first().isEmpty())
            assertEquals(0L, queryRowCount("expenses"))
            assertEquals(0L, queryRowCount("receipts"))
            assertEquals(0L, queryRowCount("receipt_items"))
        }

    @Test
    fun roomRepository_roundTripsAndUpdatesCategoryColumn() = runTest {
        val repository = RoomExpenseRepository(dao)
        val occurredAt = Instant.parse("2026-12-10T06:52:00Z")

        val expenseId = repository.addExpense(
            NewExpense(
                amountMinor = 32000L,
                currencyCode = "INR",
                merchant = "Fresh Mart",
                note = "Weekly staples",
                occurredAt = occurredAt,
                category = "Groceries",
            ),
        )

        val loaded = repository.observeExpense(expenseId).first()!!
        assertEquals("Groceries", loaded.category)

        repository.updateExpense(loaded.copy(category = "Food & Dining"))
        assertEquals("Food & Dining", repository.observeExpense(expenseId).first()?.category)

        repository.updateExpense(loaded.copy(category = null))
        assertNull(repository.observeExpense(expenseId).first()?.category)
    }

    private fun queryRowCount(tableName: String): Long {
        database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM $tableName").use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getLong(0)
        }
    }
}
