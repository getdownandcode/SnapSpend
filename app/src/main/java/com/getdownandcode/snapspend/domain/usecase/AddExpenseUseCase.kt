package com.getdownandcode.snapspend.domain.usecase

import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import java.util.Locale
import javax.inject.Inject

class AddExpenseUseCase @Inject constructor(
    private val expenseRepository: ExpenseRepository,
) {
    suspend operator fun invoke(expense: NewExpense): Long {
        require(expense.amountMinor > 0L) { "Expense amount must be positive" }
        val normalizedMerchant = expense.merchant.trim()
        require(normalizedMerchant.isNotEmpty()) { "Merchant must not be blank" }
        val normalizedCurrency = expense.currencyCode.trim().uppercase(Locale.ROOT)
        require(normalizedCurrency.length == 3 && normalizedCurrency.all { it in 'A'..'Z' }) {
            "Invalid currency code"
        }
        val normalizedNote = expense.note?.trim()?.takeIf { it.isNotEmpty() }

        return expenseRepository.addExpense(
            expense.copy(
                currencyCode = normalizedCurrency,
                merchant = normalizedMerchant,
                note = normalizedNote,
            ),
        )
    }
}
