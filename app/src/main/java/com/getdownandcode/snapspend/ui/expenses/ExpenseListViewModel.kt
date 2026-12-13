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

    val uiState: StateFlow<ExpenseListUiState> = combine(
        observeExpensesUseCase(),
        selectedCategory,
    ) { expenses, category ->
        if (expenses.isEmpty()) {
            ExpenseListUiState.Empty
        } else {
            val filtered = if (category == null) {
                expenses
            } else {
                expenses.filter { it.category == category }
            }
            ExpenseListUiState.Content(
                expenses = filtered,
                selectedCategory = category,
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
}
