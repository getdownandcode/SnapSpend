package com.getdownandcode.snapspend.ui.expensedetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.usecase.ObserveExpenseUseCase
import com.getdownandcode.snapspend.ui.navigation.SnapSpendDestinations
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ExpenseDetailsViewModel @Inject constructor(
    observeExpenseUseCase: ObserveExpenseUseCase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val expenseId: Long? = savedStateHandle.get<Long>(SnapSpendDestinations.EXPENSE_ID_ARG)

    val uiState: StateFlow<ExpenseDetailsUiState> = if (expenseId == null || expenseId <= 0L) {
        MutableStateFlow(ExpenseDetailsUiState.NotFound)
    } else {
        observeExpenseUseCase(expenseId)
            .map { expense ->
                if (expense != null) {
                    ExpenseDetailsUiState.Content(expense)
                } else {
                    ExpenseDetailsUiState.NotFound
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = ExpenseDetailsUiState.Loading,
            )
    }
}
