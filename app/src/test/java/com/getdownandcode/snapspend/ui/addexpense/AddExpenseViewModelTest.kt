package com.getdownandcode.snapspend.ui.addexpense

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import com.getdownandcode.snapspend.domain.usecase.AddExpenseUseCase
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
    private lateinit var viewModel: AddExpenseViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeExpenseRepository()
        viewModel = AddExpenseViewModel(AddExpenseUseCase(fakeRepository))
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
    fun `invalid and non-positive amounts set invalid amount error and do not save`() = runTest(testDispatcher) {
        val invalidInputs = listOf("0", "0.00", "abc", "12.345", "-50", ".50")
        viewModel.onMerchantChange("Cafe")

        for (raw in invalidInputs) {
            viewModel.onAmountChange(raw)
            viewModel.onSaveClick()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Expected INVALID for '$raw'", AmountValidationError.INVALID, state.amountError)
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
    fun `save failure emits error state keeps form values and does not navigate`() = runTest(testDispatcher) {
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
    fun `simultaneous blank fields set both validation errors and editing clears them`() = runTest(testDispatcher) {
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
    fun `prefill from receipt sets formatted amount merchant note and currency`() =
        runTest(testDispatcher) {
            viewModel.onPrefilledFromReceipt(
                note = "  Blue Tokai\nTotal 1,250.50  ",
                merchant = "  Blue Tokai  ",
                amountMinor = 125050L,
                currencyCode = " usd ",
            )

            val state = viewModel.uiState.value
            assertEquals("1,250.50", state.amountInput)
            assertEquals("Blue Tokai", state.merchantInput)
            assertEquals("Blue Tokai\nTotal 1,250.50", state.noteInput)
            assertEquals("USD", state.currencyCode)
        }

    @Test
    fun `prefill from receipt does not overwrite non blank existing fields`() =
        runTest(testDispatcher) {
            viewModel.onAmountChange("500.00")
            viewModel.onMerchantChange("Typed Merchant")
            viewModel.onNoteChange("Typed note")

            viewModel.onPrefilledFromReceipt(
                note = "Scanned receipt text",
                merchant = "Scanned Merchant",
                amountMinor = 25000L,
                currencyCode = "USD",
            )

            val state = viewModel.uiState.value
            assertEquals("500.00", state.amountInput)
            assertEquals("Typed Merchant", state.merchantInput)
            assertEquals("Typed note", state.noteInput)
            assertEquals("INR", state.currencyCode)
        }

    @Test
    fun `prefill from receipt updates currency only when amount is prefilled`() =
        runTest(testDispatcher) {
            viewModel.onPrefilledFromReceipt(
                note = "Receipt note",
                merchant = "Cafe",
                amountMinor = null,
                currencyCode = "USD",
            )

            val state = viewModel.uiState.value
            assertEquals("", state.amountInput)
            assertEquals("Cafe", state.merchantInput)
            assertEquals("Receipt note", state.noteInput)
            assertEquals("INR", state.currencyCode)
        }

    @Test
    fun `prefill from receipt is no-op while saving`() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        fakeRepository.insertGate = gate
        viewModel.onAmountChange("100")
        viewModel.onMerchantChange("Cafe")
        viewModel.onSaveClick()
        testScheduler.runCurrent()

        viewModel.onPrefilledFromReceipt(
            note = "Scanned receipt text",
            merchant = "Other",
            amountMinor = 20000L,
            currencyCode = "USD",
        )

        assertEquals("", viewModel.uiState.value.noteInput)
        assertEquals("Cafe", viewModel.uiState.value.merchantInput)
        assertEquals("100", viewModel.uiState.value.amountInput)
        assertEquals("INR", viewModel.uiState.value.currencyCode)

        gate.complete(Unit)
        advanceUntilIdle()
    }

    private class FakeExpenseRepository : ExpenseRepository {
        val savedExpenses = mutableListOf<NewExpense>()
        var shouldThrow: Boolean = false
        var insertGate: CompletableDeferred<Unit>? = null

        override fun observeExpenses(): Flow<List<Expense>> = MutableStateFlow(emptyList())

        override suspend fun addExpense(expense: NewExpense): Long {
            insertGate?.await()
            if (shouldThrow) {
                throw IllegalStateException("Simulated insert failure")
            }
            savedExpenses.add(expense)
            return savedExpenses.size.toLong()
        }
    }
}
