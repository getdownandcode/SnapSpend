package com.getdownandcode.snapspend.ui.addexpense

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import com.getdownandcode.snapspend.domain.repository.PendingReceiptHolder
import com.getdownandcode.snapspend.domain.usecase.AddExpenseUseCase
import com.getdownandcode.snapspend.domain.usecase.ObserveExpenseUseCase
import com.getdownandcode.snapspend.domain.usecase.UpdateExpenseUseCase
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddExpenseViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeExpenseRepository
    private lateinit var fakeHolder: FakePendingReceiptHolder
    private lateinit var viewModel: AddExpenseViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeExpenseRepository()
        fakeHolder = FakePendingReceiptHolder()
        viewModel = AddExpenseViewModel(
            addExpenseUseCase = AddExpenseUseCase(fakeRepository),
            observeExpenseUseCase = ObserveExpenseUseCase(fakeRepository),
            updateExpenseUseCase = UpdateExpenseUseCase(fakeRepository),
            pendingReceiptHolder = fakeHolder,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `blank amount sets blank amount error and does not save`() = runTest(testDispatcher) {
        viewModel.onAmountChange("   ")
        viewModel.onMerchantChange("Cafe")

        viewModel.onSaveClick()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AmountValidationError.BLANK, state.amountError)
        assertFalse(state.isMerchantError)
        assertFalse(state.navigateBack)
        assertTrue(fakeRepository.savedExpenses.isEmpty())
    }

    @Test
    fun `invalid and non-positive amounts set invalid amount error and do not save`() =
        runTest(testDispatcher) {
            val invalidInputs = listOf("0", "0.00", "abc", "12.345", "-50", ".50")
            viewModel.onMerchantChange("Cafe")

            for (raw in invalidInputs) {
                viewModel.onAmountChange(raw)
                viewModel.onSaveClick()
                advanceUntilIdle()

                val state = viewModel.uiState.value
                assertEquals(
                    "Expected INVALID for '$raw'",
                    AmountValidationError.INVALID,
                    state.amountError,
                )
                assertFalse(state.navigateBack)
            }
            assertTrue(fakeRepository.savedExpenses.isEmpty())
        }

    @Test
    fun `blank merchant sets merchant error and does not save`() = runTest(testDispatcher) {
        viewModel.onAmountChange("120.50")
        viewModel.onMerchantChange("  ")

        viewModel.onSaveClick()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.amountError)
        assertTrue(state.isMerchantError)
        assertFalse(state.navigateBack)
        assertTrue(fakeRepository.savedExpenses.isEmpty())
    }

    @Test
    fun `successful save maps every field trims text and navigates back`() = runTest(testDispatcher) {
        viewModel.onAmountChange(" 1,234.5 ")
        viewModel.onMerchantChange("  Blue Tokai Coffee  ")
        viewModel.onNoteChange("  Morning pour over  ")

        val beforeSave = Instant.now()
        viewModel.onSaveClick()
        advanceUntilIdle()
        val afterSave = Instant.now()

        assertEquals(1, fakeRepository.savedExpenses.size)
        val saved = fakeRepository.savedExpenses.single()
        assertEquals(123450L, saved.amountMinor)
        assertEquals("INR", saved.currencyCode)
        assertEquals("Blue Tokai Coffee", saved.merchant)
        assertEquals("Morning pour over", saved.note)
        assertNull(saved.receipt)
        assertFalse(saved.occurredAt.isBefore(beforeSave))
        assertFalse(saved.occurredAt.isAfter(afterSave))

        val state = viewModel.uiState.value
        assertTrue(state.navigateBack)
        assertFalse(state.isSaving)
        assertFalse(state.saveFailed)

        viewModel.onNavigationHandled()
        assertFalse(viewModel.uiState.value.navigateBack)
    }

    @Test
    fun `blank optional note maps to null on save`() = runTest(testDispatcher) {
        viewModel.onAmountChange("99")
        viewModel.onMerchantChange("Bookstore")
        viewModel.onNoteChange("   ")

        viewModel.onSaveClick()
        advanceUntilIdle()

        assertEquals(1, fakeRepository.savedExpenses.size)
        assertNull(fakeRepository.savedExpenses.single().note)
    }

    @Test
    fun `save failure emits error state keeps form values and does not navigate`() =
        runTest(testDispatcher) {
            fakeRepository.shouldThrow = true
            viewModel.onAmountChange("250.00")
            viewModel.onMerchantChange("Metro")
            viewModel.onNoteChange("Daily commute")

            viewModel.onSaveClick()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.saveFailed)
            assertFalse(state.isSaving)
            assertFalse(state.navigateBack)
            assertEquals("250.00", state.amountInput)
            assertEquals("Metro", state.merchantInput)
            assertEquals("Daily commute", state.noteInput)
        }

    @Test
    fun `duplicate save tap while saving only inserts once`() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        fakeRepository.insertGate = gate
        viewModel.onAmountChange("500")
        viewModel.onMerchantChange("Grocery")

        viewModel.onSaveClick()
        testScheduler.runCurrent()

        assertTrue(viewModel.uiState.value.isSaving)
        viewModel.onSaveClick()
        testScheduler.runCurrent()

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, fakeRepository.savedExpenses.size)
        assertTrue(viewModel.uiState.value.navigateBack)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun `simultaneous blank fields set both validation errors and editing clears them`() =
        runTest(testDispatcher) {
            viewModel.onSaveClick()
            advanceUntilIdle()

            val invalidState = viewModel.uiState.value
            assertEquals(AmountValidationError.BLANK, invalidState.amountError)
            assertTrue(invalidState.isMerchantError)

            viewModel.onAmountChange("50")
            assertNull(viewModel.uiState.value.amountError)
            assertTrue(viewModel.uiState.value.isMerchantError)

            viewModel.onMerchantChange("Tea")
            assertFalse(viewModel.uiState.value.isMerchantError)
        }

    @Test
    fun `consumePendingReceipt prefills amount merchant currency and date without touching note`() =
        runTest(testDispatcher) {
            val receiptDate = Instant.parse("2026-12-01T10:15:00Z")
            val receipt = sampleReceipt(occurredAt = receiptDate)
            fakeHolder.set(receipt)

            viewModel.consumePendingReceipt()

            val state = viewModel.uiState.value
            assertEquals("1,250.50", state.amountInput)
            assertEquals("Blue Tokai", state.merchantInput)
            assertEquals("", state.noteInput)
            assertEquals("USD", state.currencyCode)
            assertEquals(receiptDate, state.expenseDate)
            assertNull(fakeHolder.current)
        }

    @Test
    fun `consumePendingReceipt does not overwrite non blank typed fields`() =
        runTest(testDispatcher) {
            viewModel.onAmountChange("500.00")
            viewModel.onMerchantChange("Typed Merchant")
            viewModel.onNoteChange("Typed note")
            fakeHolder.set(sampleReceipt())

            viewModel.consumePendingReceipt()

            val state = viewModel.uiState.value
            assertEquals("500.00", state.amountInput)
            assertEquals("Typed Merchant", state.merchantInput)
            assertEquals("Typed note", state.noteInput)
            assertEquals("INR", state.currencyCode)
        }

    @Test
    fun `consumePendingReceipt updates currency only when amount is prefilled`() =
        runTest(testDispatcher) {
            fakeHolder.set(sampleReceipt(totalAmountMinor = null, currencyCode = "USD"))

            viewModel.consumePendingReceipt()

            val state = viewModel.uiState.value
            assertEquals("", state.amountInput)
            assertEquals("Blue Tokai", state.merchantInput)
            assertEquals("", state.noteInput)
            assertEquals("INR", state.currencyCode)
        }

    @Test
    fun `save attaches consumed receipt and uses receipt occurredAt`() = runTest(testDispatcher) {
        val receiptDate = Instant.parse("2026-11-20T14:30:00Z")
        val receipt = sampleReceipt(occurredAt = receiptDate)
        fakeHolder.set(receipt)

        viewModel.consumePendingReceipt()
        viewModel.onNoteChange("Team coffee")
        viewModel.onSaveClick()
        advanceUntilIdle()

        assertEquals(1, fakeRepository.savedExpenses.size)
        val saved = fakeRepository.savedExpenses.single()
        assertEquals(receipt, saved.receipt)
        assertEquals(receiptDate, saved.occurredAt)
        assertEquals("Team coffee", saved.note)
    }

    @Test
    fun `onCurrencyChange normalizes lowercase code and save uses it`() = runTest(testDispatcher) {
        viewModel.onCurrencyChange(" usd ")
        assertEquals("USD", viewModel.uiState.value.currencyCode)

        viewModel.onAmountChange("10")
        viewModel.onMerchantChange("Cafe")
        viewModel.onSaveClick()
        advanceUntilIdle()

        val saved = fakeRepository.savedExpenses.single()
        assertEquals("USD", saved.currencyCode)
        assertEquals(1_000L, saved.amountMinor)
    }

    @Test
    fun `onCurrencyChange ignores invalid currency codes`() = runTest(testDispatcher) {
        val invalidCodes = listOf("XX", "TOOLONG", "123")

        for (code in invalidCodes) {
            viewModel.onCurrencyChange(code)
            assertEquals(
                "Expected INR to stay selected after '$code'",
                "INR",
                viewModel.uiState.value.currencyCode,
            )
        }
    }

    @Test
    fun `onCurrencyChange clears amount error and save failure flags`() =
        runTest(testDispatcher) {
            viewModel.onSaveClick()
            advanceUntilIdle()
            assertEquals(AmountValidationError.BLANK, viewModel.uiState.value.amountError)

            viewModel.onCurrencyChange("USD")
            assertNull(viewModel.uiState.value.amountError)

            fakeRepository.shouldThrow = true
            viewModel.onAmountChange("250.00")
            viewModel.onMerchantChange("Metro")
            viewModel.onSaveClick()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.saveFailed)

            viewModel.onCurrencyChange("EUR")
            val state = viewModel.uiState.value
            assertEquals("EUR", state.currencyCode)
            assertFalse(state.saveFailed)
        }

    @Test
    fun `onEditExpenseStarted prefills blank fields with formatted amount and sets edit mode`() =
        runTest(testDispatcher) {
            val occurredAt = Instant.parse("2026-12-10T06:52:00Z")
            val receipt = sampleReceipt(totalAmountMinor = 125050L, currencyCode = "USD", occurredAt = occurredAt)
            fakeRepository.observedExpenses[42L] = MutableStateFlow(
                Expense(
                    id = 42L,
                    amountMinor = 125050L,
                    currencyCode = "USD",
                    merchant = "Donebiryani Mane",
                    note = "Lunch order",
                    occurredAt = occurredAt,
                    receipt = receipt,
                ),
            )

            viewModel.onEditExpenseStarted(42L)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isEditMode)
            assertEquals("1,250.50", state.amountInput)
            assertEquals("Donebiryani Mane", state.merchantInput)
            assertEquals("Lunch order", state.noteInput)
            assertEquals("USD", state.currencyCode)
            assertEquals(occurredAt, state.expenseDate)
        }

    @Test
    fun `onEditExpenseStarted only prefills still-blank fields and leaves non-blank input intact`() =
        runTest(testDispatcher) {
            val occurredAt = Instant.parse("2026-12-10T06:52:00Z")
            fakeRepository.observedExpenses[7L] = MutableStateFlow(
                Expense(
                    id = 7L,
                    amountMinor = 21500L,
                    currencyCode = "INR",
                    merchant = "Donebiryani Mane",
                    note = "Original note",
                    occurredAt = occurredAt,
                    receipt = null,
                ),
            )
            viewModel.onAmountChange("300.00")
            viewModel.onMerchantChange("Typed Merchant")

            viewModel.onEditExpenseStarted(7L)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isEditMode)
            assertEquals("300.00", state.amountInput)
            assertEquals("Typed Merchant", state.merchantInput)
            assertEquals("Original note", state.noteInput)
            assertEquals("INR", state.currencyCode)
            assertEquals(occurredAt, state.expenseDate)
        }

    @Test
    fun `onEditExpenseStarted leaves form as normal add when expense is null`() =
        runTest(testDispatcher) {
            fakeRepository.observedExpenses[99L] = MutableStateFlow(null)

            viewModel.onEditExpenseStarted(99L)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isEditMode)
            assertEquals("", state.amountInput)
            assertEquals("", state.merchantInput)
            assertEquals("", state.noteInput)
            assertNull(state.expenseDate)
        }

    @Test
    fun `edit save updates expense with same id and attached receipt without calling add`() =
        runTest(testDispatcher) {
            val occurredAt = Instant.parse("2026-12-10T06:52:00Z")
            val receipt = sampleReceipt(totalAmountMinor = 21500L, currencyCode = "INR", occurredAt = occurredAt)
            fakeRepository.observedExpenses[12L] = MutableStateFlow(
                Expense(
                    id = 12L,
                    amountMinor = 21500L,
                    currencyCode = "INR",
                    merchant = "Wrong Merchant",
                    note = "Initial",
                    occurredAt = occurredAt,
                    receipt = receipt,
                ),
            )

            viewModel.onEditExpenseStarted(12L)
            advanceUntilIdle()

            viewModel.onAmountChange("250.00")
            viewModel.onMerchantChange("  Donebiryani Mane  ")
            viewModel.onNoteChange("  Corrected  ")
            viewModel.onSaveClick()
            advanceUntilIdle()

            assertTrue(fakeRepository.savedExpenses.isEmpty())
            assertEquals(1, fakeRepository.updatedExpenses.size)
            val updated = fakeRepository.updatedExpenses.single()
            assertEquals(12L, updated.id)
            assertEquals(25000L, updated.amountMinor)
            assertEquals("INR", updated.currencyCode)
            assertEquals("Donebiryani Mane", updated.merchant)
            assertEquals("Corrected", updated.note)
            assertEquals(occurredAt, updated.occurredAt)
            assertEquals(receipt, updated.receipt)
            assertTrue(viewModel.uiState.value.navigateBack)
        }

    @Test
    fun `invalid edit save sets validation error and does not update or navigate`() =
        runTest(testDispatcher) {
            val occurredAt = Instant.parse("2026-12-10T06:52:00Z")
            fakeRepository.observedExpenses[5L] = MutableStateFlow(
                Expense(
                    id = 5L,
                    amountMinor = 21500L,
                    currencyCode = "INR",
                    merchant = "Cafe",
                    note = null,
                    occurredAt = occurredAt,
                ),
            )

            viewModel.onEditExpenseStarted(5L)
            advanceUntilIdle()

            viewModel.onAmountChange("0.00")
            viewModel.onMerchantChange("  ")
            viewModel.onSaveClick()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(AmountValidationError.INVALID, state.amountError)
            assertTrue(state.isMerchantError)
            assertFalse(state.navigateBack)
            assertTrue(fakeRepository.updatedExpenses.isEmpty())
            assertTrue(fakeRepository.savedExpenses.isEmpty())
        }

    @Test
    fun `consumePendingReceipt does not override an in-progress edit`() =
        runTest(testDispatcher) {
            val occurredAt = Instant.parse("2026-12-10T06:52:00Z")
            fakeRepository.observedExpenses[8L] = MutableStateFlow(
                Expense(
                    id = 8L,
                    amountMinor = 21500L,
                    currencyCode = "INR",
                    merchant = "Donebiryani Mane",
                    note = "Existing",
                    occurredAt = occurredAt,
                ),
            )
            viewModel.onEditExpenseStarted(8L)
            advanceUntilIdle()

            val pending = sampleReceipt(totalAmountMinor = 99900L, currencyCode = "USD")
            fakeHolder.set(pending)
            viewModel.consumePendingReceipt()

            val state = viewModel.uiState.value
            assertTrue(state.isEditMode)
            assertEquals("215.00", state.amountInput)
            assertEquals("Donebiryani Mane", state.merchantInput)
            assertEquals("Existing", state.noteInput)
            assertEquals("INR", state.currencyCode)
            assertEquals(pending, fakeHolder.current)
        }

    @Test
    fun `save persists selected category on NewExpense`() = runTest(testDispatcher) {
        viewModel.onAmountChange("350")
        viewModel.onMerchantChange("Donebiryani Mane")
        viewModel.onCategoryChange("Food & Dining")

        viewModel.onSaveClick()
        advanceUntilIdle()

        val saved = fakeRepository.savedExpenses.single()
        assertEquals("Food & Dining", saved.category)
        assertTrue(viewModel.uiState.value.navigateBack)
    }

    @Test
    fun `edit mode prefills category and updates edited category`() = runTest(testDispatcher) {
        val occurredAt = Instant.parse("2026-12-10T06:52:00Z")
        fakeRepository.observedExpenses[19L] = MutableStateFlow(
            Expense(
                id = 19L,
                amountMinor = 45000L,
                currencyCode = "INR",
                merchant = "Metro Station",
                note = null,
                occurredAt = occurredAt,
                category = "Transport",
            ),
        )

        viewModel.onEditExpenseStarted(19L)
        advanceUntilIdle()

        assertEquals("Transport", viewModel.uiState.value.selectedCategory)

        viewModel.onCategoryChange("Travel")
        viewModel.onSaveClick()
        advanceUntilIdle()

        val updated = fakeRepository.updatedExpenses.single()
        assertEquals("Travel", updated.category)

        viewModel.onCategoryChange(null)
        viewModel.onSaveClick()
        advanceUntilIdle()

        assertNull(fakeRepository.updatedExpenses.last().category)
    }

    private fun sampleReceipt(
        totalAmountMinor: Long? = 125050L,
        currencyCode: String = " usd ",
        occurredAt: Instant? = Instant.parse("2026-12-01T10:15:00Z"),
    ): ReceiptDetails = ReceiptDetails(
        merchant = "  Blue Tokai  ",
        totalAmountMinor = totalAmountMinor,
        subtotalAmountMinor = 110000L,
        taxAmountMinor = 15050L,
        tipAmountMinor = null,
        transactionId = "TXN-100",
        receiptNumber = "ORD-200",
        paymentMethod = "Visa",
        occurredAt = occurredAt,
        currencyCode = currencyCode,
        items = listOf(ReceiptLineItem(description = "Pour Over", quantityMilli = 2000L, lineTotalMinor = 110000L)),
        rawOcrText = "Blue Tokai\nPour Over x2 1100.00\nTotal 1250.50",
    )

    private class FakePendingReceiptHolder : PendingReceiptHolder {
        var current: ReceiptDetails? = null

        override fun set(receipt: ReceiptDetails?) {
            current = receipt
        }

        override fun consume(): ReceiptDetails? {
            val value = current
            current = null
            return value
        }

        override fun clear() {
            current = null
        }
    }

    private class FakeExpenseRepository : ExpenseRepository {
        val savedExpenses = mutableListOf<NewExpense>()
        val updatedExpenses = mutableListOf<Expense>()
        val observedExpenses = mutableMapOf<Long, MutableStateFlow<Expense?>>()
        var shouldThrow: Boolean = false
        var insertGate: CompletableDeferred<Unit>? = null

        override fun observeExpenses(): Flow<List<Expense>> = MutableStateFlow(emptyList())

        override fun observeExpense(id: Long): Flow<Expense?> =
            observedExpenses.getOrPut(id) { MutableStateFlow(null) }

        override suspend fun addExpense(expense: NewExpense): Long {
            insertGate?.await()
            if (shouldThrow) {
                throw IllegalStateException("Simulated insert failure")
            }
            savedExpenses.add(expense)
            return savedExpenses.size.toLong()
        }

        override suspend fun updateExpense(expense: Expense) {
            insertGate?.await()
            if (shouldThrow) {
                throw IllegalStateException("Simulated update failure")
            }
            updatedExpenses.add(expense)
        }

        override suspend fun deleteExpense(id: Long) = Unit
    }
}
