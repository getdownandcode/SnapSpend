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

    @Test
    fun `search filters merchant and note case-insensitively combines with category and preserves unfiltered export source`() =
        runTest(testDispatcher) {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect {}
            }
            val coffee = expense(
                id = 3L,
                merchant = "Blue Tokai",
                category = "Food & Dining",
                note = "Morning espresso",
            )
            val metro = expense(
                id = 2L,
                merchant = "Metro Station",
                category = "Transport",
                note = "Monthly Tokai pass",
            )
            val corner = expense(
                id = 1L,
                merchant = "Corner Shop",
                category = null,
                note = null,
            )
            val all = listOf(coffee, metro, corner)
            fakeRepository.expenses.value = all
            advanceUntilIdle()

            // Blank/whitespace query keeps all expenses.
            viewModel.onSearchQueryChange("   ")
            advanceUntilIdle()
            val blankResult = viewModel.uiState.value as ExpenseListUiState.Content
            assertEquals(all, blankResult.expenses)
            assertEquals("   ", blankResult.searchQuery)
            assertEquals(all, blankResult.allExpenses)

            // Merchant substring match (case-insensitive, trimmed).
            viewModel.onSearchQueryChange(" blue ")
            advanceUntilIdle()
            val merchantMatch = viewModel.uiState.value as ExpenseListUiState.Content
            assertEquals(listOf(coffee), merchantMatch.expenses)
            assertEquals(" blue ", merchantMatch.searchQuery)
            assertEquals(all, merchantMatch.allExpenses)

            // Note match across categories (trimmed, case-insensitive) and combined category filter.
            viewModel.onSearchQueryChange("tokai")
            advanceUntilIdle()
            val noteAndMerchantMatch = viewModel.uiState.value as ExpenseListUiState.Content
            assertEquals(listOf(coffee, metro), noteAndMerchantMatch.expenses)
            assertEquals(all, noteAndMerchantMatch.allExpenses)

            viewModel.onCategoryFilterChange("Transport")
            advanceUntilIdle()
            val combinedMatch = viewModel.uiState.value as ExpenseListUiState.Content
            assertEquals(listOf(metro), combinedMatch.expenses)
            assertEquals(all, combinedMatch.allExpenses)

            // Non-matching query keeps Content with empty list and still exposes allExpenses unfiltered.
            viewModel.onSearchQueryChange("nonexistent")
            advanceUntilIdle()
            val noMatch = viewModel.uiState.value as ExpenseListUiState.Content
            assertTrue(noMatch.expenses.isEmpty())
            assertEquals("nonexistent", noMatch.searchQuery)
            assertEquals(all, noMatch.allExpenses)

            // Clearing search and category restores the full list.
            viewModel.onSearchQueryChange("")
            viewModel.onCategoryFilterChange(null)
            advanceUntilIdle()
            val restored = viewModel.uiState.value as ExpenseListUiState.Content
            assertEquals(all, restored.expenses)
            assertEquals("", restored.searchQuery)
            assertEquals(all, restored.allExpenses)
        }

    private fun expense(
        id: Long,
        merchant: String,
        category: String?,
        note: String? = null,
    ): Expense = Expense(
        id = id,
        amountMinor = id * 1_000L,
        currencyCode = "INR",
        merchant = merchant,
        note = note,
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
