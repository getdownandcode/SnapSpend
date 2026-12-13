package com.getdownandcode.snapspend.domain.usecase

import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import javax.inject.Inject

class AddExpenseUseCase @Inject constructor(
    private val expenseRepository: ExpenseRepository,
) {
    suspend operator fun invoke(expense: NewExpense): Long {
        val validated = validateAndNormalizeExpenseFields(
            amountMinor = expense.amountMinor,
            merchant = expense.merchant,
            currencyCode = expense.currencyCode,
            note = expense.note,
            category = expense.category,
        )

        return expenseRepository.addExpense(
            expense.copy(
                currencyCode = validated.currencyCode,
                merchant = validated.merchant,
                note = validated.note,
                category = validated.category,
            ),
        )
    }
}
