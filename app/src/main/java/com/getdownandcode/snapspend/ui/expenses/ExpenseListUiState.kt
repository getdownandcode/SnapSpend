package com.getdownandcode.snapspend.ui.expenses

import com.getdownandcode.snapspend.domain.model.Expense

sealed interface ExpenseListUiState {
    data object Loading : ExpenseListUiState
    data object Empty : ExpenseListUiState
    data class Content(
        val expenses: List<Expense>,
        val selectedCategory: String? = null,
        val searchQuery: String = "",
        val allExpenses: List<Expense> = expenses,
    ) : ExpenseListUiState
}
