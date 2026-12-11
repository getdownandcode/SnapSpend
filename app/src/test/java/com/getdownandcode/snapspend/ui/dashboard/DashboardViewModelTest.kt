package com.getdownandcode.snapspend.ui.dashboard

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import com.getdownandcode.snapspend.domain.usecase.ObserveExpensesUseCase
import java.time.Instant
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeExpenseRepository
    private lateinit var viewModel: DashboardViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeExpenseRepository()
        viewModel = DashboardViewModel(
            observeExpensesUseCase = ObserveExpensesUseCase(fakeRepository),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `empty repository produces empty state`() = runTest(testDispatcher) {
        advanceUntilIdle()

        assertEquals(DashboardUiState.Empty, viewModel.uiState.value)
    }

    @Test
    fun `single currency content hides selector and selects INR`() = runTest(testDispatcher) {
        fakeRepository.expenses.value = listOf(
            expense(id = 1L, currencyCode = "INR", amountMinor = 1_000L),
            expense(id = 2L, currencyCode = "INR", amountMinor = 2_000L),
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as DashboardUiState.Content
        assertFalse(state.showCurrencySelector)
        assertEquals("INR", state.selectedCurrencyCode)
        assertEquals(2, state.totals.single().expenseCount)
        assertEquals(3_000L, state.selectedTotal?.allTimeMinor)
    }

    @Test
    fun `multiple currencies show selector and default to INR when present`() =
        runTest(testDispatcher) {
            fakeRepository.expenses.value = listOf(
                expense(id = 1L, currencyCode = "USD", amountMinor = 1_500L),
                expense(id = 2L, currencyCode = "INR", amountMinor = 2_000L),
            )

            advanceUntilIdle()

            val state = viewModel.uiState.value as DashboardUiState.Content
            assertTrue(state.showCurrencySelector)
            assertEquals("INR", state.selectedCurrencyCode)
            assertEquals("INR", state.selectedTotal?.currencyCode)
        }

    @Test
    fun `multiple currencies default to first alphabetical code without INR`() =
        runTest(testDispatcher) {
            fakeRepository.expenses.value = listOf(
                expense(id = 1L, currencyCode = "USD", amountMinor = 1_500L),
                expense(id = 2L, currencyCode = "EUR", amountMinor = 2_000L),
            )

            advanceUntilIdle()

            val state = viewModel.uiState.value as DashboardUiState.Content
            assertEquals("EUR", state.selectedCurrencyCode)
        }

    @Test
    fun `onCurrencySelected switches the selected total`() = runTest(testDispatcher) {
        fakeRepository.expenses.value = listOf(
            expense(id = 1L, currencyCode = "USD", amountMinor = 1_500L),
            expense(id = 2L, currencyCode = "INR", amountMinor = 2_000L),
        )
        advanceUntilIdle()

        viewModel.onCurrencySelected("usd")

        val state = viewModel.uiState.value as DashboardUiState.Content
        assertEquals("USD", state.selectedCurrencyCode)
        assertEquals(1_500L, state.selectedTotal?.allTimeMinor)
    }

    @Test
    fun `onCurrencySelected ignores codes absent from the current totals`() = runTest(testDispatcher) {
        fakeRepository.expenses.value = listOf(
            expense(id = 1L, currencyCode = "USD", amountMinor = 1_500L),
            expense(id = 2L, currencyCode = "INR", amountMinor = 2_000L),
        )
        advanceUntilIdle()

        viewModel.onCurrencySelected("EUR")

        val state = viewModel.uiState.value as DashboardUiState.Content
        assertEquals("INR", state.selectedCurrencyCode)
        assertEquals("INR", state.selectedTotal?.currencyCode)
    }

    @Test
    fun `recent expenses are capped at five preserving input order`() = runTest(testDispatcher) {
        fakeRepository.expenses.value = (6L downTo 1L).map { id ->
            expense(id = id, currencyCode = "INR", amountMinor = id * 100L)
        }

        advanceUntilIdle()

        val state = viewModel.uiState.value as DashboardUiState.Content
        assertEquals(listOf(6L, 5L, 4L, 3L, 2L), state.recentExpenses.map { it.id })
    }

    private fun expense(
        id: Long,
        currencyCode: String,
        amountMinor: Long,
        occurredAt: Instant = Instant.now(),
    ): Expense = Expense(
        id = id,
        amountMinor = amountMinor,
        currencyCode = currencyCode,
        merchant = "Merchant $id",
        note = null,
        occurredAt = occurredAt,
    )

    private class FakeExpenseRepository : ExpenseRepository {
        val expenses = MutableStateFlow<List<Expense>>(emptyList())

        override fun observeExpenses(): Flow<List<Expense>> = expenses

        override fun observeExpense(id: Long): Flow<Expense?> = MutableStateFlow(null)

        override suspend fun addExpense(expense: NewExpense): Long = 0L

        override suspend fun updateExpense(expense: Expense) = Unit

        override suspend fun deleteExpense(id: Long) = Unit
    }
}
