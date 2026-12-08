package com.getdownandcode.snapspend.domain.usecase

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveExpensesUseCase @Inject constructor(
    private val expenseRepository: ExpenseRepository,
) {
    operator fun invoke(): Flow<List<Expense>> = expenseRepository.observeExpenses()
}
