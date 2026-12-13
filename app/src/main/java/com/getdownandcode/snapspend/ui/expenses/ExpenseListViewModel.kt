package com.getdownandcode.snapspend.ui.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.model.ExpenseCategories
import com.getdownandcode.snapspend.domain.usecase.ObserveExpensesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ExpenseListViewModel @Inject constructor(
    observeExpensesUseCase: ObserveExpensesUseCase,
) : ViewModel() {
    private val selectedCategory = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<ExpenseListUiState> = combine(
        observeExpensesUseCase(),
        selectedCategory,
        searchQuery,
    ) { expenses, category, query ->
        if (expenses.isEmpty()) {
            ExpenseListUiState.Empty
        } else {
            val trimmedQuery = query.trim()
            val filtered = expenses.filter { expense ->
                val matchesCategory = category == null || expense.category == category
                val matchesQuery = trimmedQuery.isEmpty() ||
                    expense.merchant.contains(trimmedQuery, ignoreCase = true) ||
                    expense.note?.contains(trimmedQuery, ignoreCase = true) == true
                matchesCategory && matchesQuery
            }
            ExpenseListUiState.Content(
                expenses = filtered,
                selectedCategory = category,
                searchQuery = query,
                allExpenses = expenses,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ExpenseListUiState.Loading,
    )

    fun onCategoryFilterChange(category: String?) {
        selectedCategory.value = ExpenseCategories.normalizeOrNull(category)
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }
}
