package com.getdownandcode.snapspend.domain.usecase

import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import javax.inject.Inject

class DeleteExpenseUseCase @Inject constructor(
    private val expenseRepository: ExpenseRepository,
) {
    suspend operator fun invoke(id: Long) {
        require(id > 0L) { "Expense id must be positive" }
        expenseRepository.deleteExpense(id)
    }
}
