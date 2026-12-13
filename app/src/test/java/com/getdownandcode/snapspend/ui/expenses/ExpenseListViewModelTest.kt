package com.getdownandcode.snapspend.ui.expenses

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import com.getdownandcode.snapspend.domain.usecase.ObserveExpensesUseCase
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseListViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeExpenseRepository
    private lateinit var viewModel: ExpenseListViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeExpenseRepository()
        viewModel = ExpenseListViewModel(
            observeExpensesUseCase = ObserveExpensesUseCase(fakeRepository),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `empty repository emits empty state`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()

        assertEquals(ExpenseListUiState.Empty, viewModel.uiState.value)
    }

    @Test
    fun `category filter narrows list and clearing filter restores all expenses`() =
        runTest(testDispatcher) {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect {}
            }
            val dining = expense(id = 3L, merchant = "Cafe", category = "Food & Dining")
            val transport = expense(id = 2L, merchant = "Metro", category = "Transport")
            val uncategorized = expense(id = 1L, merchant = "Corner Shop", category = null)
            fakeRepository.expenses.value = listOf(dining, transport, uncategorized)
            advanceUntilIdle()

            val initial = viewModel.uiState.value as ExpenseListUiState.Content
            assertNull(initial.selectedCategory)
            assertEquals(listOf(dining, transport, uncategorized), initial.expenses)

            viewModel.onCategoryFilterChange("Transport")
            advanceUntilIdle()

            val filtered = viewModel.uiState.value as ExpenseListUiState.Content
            assertEquals("Transport", filtered.selectedCategory)
            assertEquals(listOf(transport), filtered.expenses)

            viewModel.onCategoryFilterChange("Health")
            advanceUntilIdle()

            val emptyFiltered = viewModel.uiState.value as ExpenseListUiState.Content
            assertEquals("Health", emptyFiltered.selectedCategory)
            assertTrue(emptyFiltered.expenses.isEmpty())

            viewModel.onCategoryFilterChange(null)
            advanceUntilIdle()

            val restored = viewModel.uiState.value as ExpenseListUiState.Content
            assertNull(restored.selectedCategory)
            assertEquals(listOf(dining, transport, uncategorized), restored.expenses)
        }

    private fun expense(
        id: Long,
        merchant: String,
        category: String?,
    ): Expense = Expense(
        id = id,
        amountMinor = id * 1_000L,
        currencyCode = "INR",
        merchant = merchant,
        note = null,
        occurredAt = Instant.parse("2026-12-10T08:00:00Z"),
        category = category,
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
