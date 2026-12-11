package com.getdownandcode.snapspend.ui.expensedetails

import com.getdownandcode.snapspend.domain.model.Expense

sealed interface ExpenseDetailsUiState {
    data object Loading : ExpenseDetailsUiState
    data object NotFound : ExpenseDetailsUiState
    data class Content(
        val expense: Expense,
        val deleted: Boolean = false,
    ) : ExpenseDetailsUiState
}
