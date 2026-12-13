package com.getdownandcode.snapspend.domain.usecase

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import javax.inject.Inject

class UpdateExpenseUseCase @Inject constructor(
    private val expenseRepository: ExpenseRepository,
) {
    suspend operator fun invoke(expense: Expense) {
        require(expense.id > 0L) { "Expense id must be positive" }
        val validated = validateAndNormalizeExpenseFields(
            amountMinor = expense.amountMinor,
            merchant = expense.merchant,
            currencyCode = expense.currencyCode,
            note = expense.note,
            category = expense.category,
        )

        expenseRepository.updateExpense(
            expense.copy(
                currencyCode = validated.currencyCode,
                merchant = validated.merchant,
                note = validated.note,
                category = validated.category,
            ),
        )
    }
}
