package com.getdownandcode.snapspend.ui.expensedetails

import androidx.lifecycle.SavedStateHandle
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import com.getdownandcode.snapspend.domain.usecase.DeleteExpenseUseCase
import com.getdownandcode.snapspend.domain.usecase.ObserveExpenseUseCase
import com.getdownandcode.snapspend.ui.navigation.SnapSpendDestinations
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseDetailsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeExpenseRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeExpenseRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `emits Content when expense is emitted and NotFound when null`() =
        runTest(testDispatcher) {
            val expense = Expense(
                id = 7L,
                amountMinor = 25000L,
                currencyCode = "INR",
                merchant = "Blue Tokai",
                note = "Coffee",
                occurredAt = Instant.parse("2026-12-08T10:00:00Z"),
            )
            fakeRepository.expenseFlow.value = expense

            val viewModel = ExpenseDetailsViewModel(
                observeExpenseUseCase = ObserveExpenseUseCase(fakeRepository),
                deleteExpenseUseCase = DeleteExpenseUseCase(fakeRepository),
                savedStateHandle = SavedStateHandle(mapOf(SnapSpendDestinations.EXPENSE_ID_ARG to 7L)),
            )

            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }

            testScheduler.advanceUntilIdle()
            assertEquals(ExpenseDetailsUiState.Content(expense), viewModel.uiState.value)

            fakeRepository.expenseFlow.value = null
            testScheduler.advanceUntilIdle()
            assertEquals(ExpenseDetailsUiState.NotFound, viewModel.uiState.value)
        }

    @Test
    fun `deleteExpense records deleted id and sets deleted flag even when flow emits null`() =
        runTest(testDispatcher) {
            val expense = Expense(
                id = 7L,
                amountMinor = 25000L,
                currencyCode = "INR",
                merchant = "Blue Tokai",
                note = "Coffee",
                occurredAt = Instant.parse("2026-12-08T10:00:00Z"),
            )
            fakeRepository.expenseFlow.value = expense
            fakeRepository.clearFlowOnDelete = true

            val viewModel = ExpenseDetailsViewModel(
                observeExpenseUseCase = ObserveExpenseUseCase(fakeRepository),
                deleteExpenseUseCase = DeleteExpenseUseCase(fakeRepository),
                savedStateHandle = SavedStateHandle(mapOf(SnapSpendDestinations.EXPENSE_ID_ARG to 7L)),
            )

            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }

            testScheduler.advanceUntilIdle()
            viewModel.deleteExpense()
            testScheduler.advanceUntilIdle()

            assertEquals(listOf(7L), fakeRepository.deletedIds)
            assertEquals(
                ExpenseDetailsUiState.Content(expense = expense, deleted = true),
                viewModel.uiState.value,
            )
        }

    @Test
    fun `deleteExpense failure leaves Content state unchanged without crashing`() =
        runTest(testDispatcher) {
            val expense = Expense(
                id = 7L,
                amountMinor = 25000L,
                currencyCode = "INR",
                merchant = "Blue Tokai",
                note = null,
                occurredAt = Instant.parse("2026-12-08T10:00:00Z"),
            )
            fakeRepository.expenseFlow.value = expense
            fakeRepository.shouldThrowOnDelete = true

            val viewModel = ExpenseDetailsViewModel(
                observeExpenseUseCase = ObserveExpenseUseCase(fakeRepository),
                deleteExpenseUseCase = DeleteExpenseUseCase(fakeRepository),
                savedStateHandle = SavedStateHandle(mapOf(SnapSpendDestinations.EXPENSE_ID_ARG to 7L)),
            )

            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }

            testScheduler.advanceUntilIdle()
            viewModel.deleteExpense()
            testScheduler.advanceUntilIdle()

            assertEquals(
                ExpenseDetailsUiState.Content(expense = expense, deleted = false),
                viewModel.uiState.value,
            )
        }

    private class FakeExpenseRepository : ExpenseRepository {
        val expenseFlow = MutableStateFlow<Expense?>(null)
        val deletedIds = mutableListOf<Long>()
        var clearFlowOnDelete: Boolean = false
        var shouldThrowOnDelete: Boolean = false

        override fun observeExpenses(): Flow<List<Expense>> = MutableStateFlow(emptyList())

        override fun observeExpense(id: Long): Flow<Expense?> = expenseFlow

        override suspend fun addExpense(expense: NewExpense): Long = 0L

        override suspend fun updateExpense(expense: Expense) = Unit

        override suspend fun deleteExpense(id: Long) {
            if (shouldThrowOnDelete) {
                throw IllegalStateException("Simulated delete failure")
            }
            deletedIds.add(id)
            if (clearFlowOnDelete) {
                expenseFlow.value = null
            }
        }
    }
}
