package com.getdownandcode.snapspend.ui.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.usecase.ObserveExpensesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ExpenseListViewModel @Inject constructor(
    observeExpensesUseCase: ObserveExpensesUseCase,
) : ViewModel() {
    val uiState: StateFlow<ExpenseListUiState> = observeExpensesUseCase()
        .map { expenses ->
            if (expenses.isEmpty()) {
                ExpenseListUiState.Empty
            } else {
                ExpenseListUiState.Content(expenses)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ExpenseListUiState.Loading,
        )
}
