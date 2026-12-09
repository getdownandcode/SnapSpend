package com.getdownandcode.snapspend.ui.expensedetails

import androidx.lifecycle.SavedStateHandle
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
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

    private class FakeExpenseRepository : ExpenseRepository {
        val expenseFlow = MutableStateFlow<Expense?>(null)

        override fun observeExpenses(): Flow<List<Expense>> = MutableStateFlow(emptyList())

        override fun observeExpense(id: Long): Flow<Expense?> = expenseFlow

        override suspend fun addExpense(expense: NewExpense): Long = 0L
    }
}
