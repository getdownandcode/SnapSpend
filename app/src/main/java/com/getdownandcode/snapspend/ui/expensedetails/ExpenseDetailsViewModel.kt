package com.getdownandcode.snapspend.ui.expensedetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.usecase.DeleteExpenseUseCase
import com.getdownandcode.snapspend.domain.usecase.ObserveExpenseUseCase
import com.getdownandcode.snapspend.ui.navigation.SnapSpendDestinations
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ExpenseDetailsViewModel @Inject constructor(
    observeExpenseUseCase: ObserveExpenseUseCase,
    private val deleteExpenseUseCase: DeleteExpenseUseCase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private enum class DeleteStatus {
        IDLE,
        DELETING,
        DELETED,
    }

    private val expenseId: Long? = savedStateHandle.get<Long>(SnapSpendDestinations.EXPENSE_ID_ARG)
    private val deleteStatus = MutableStateFlow(DeleteStatus.IDLE)
    private var lastObservedExpense: Expense? = null

    val uiState: StateFlow<ExpenseDetailsUiState> = if (expenseId == null || expenseId <= 0L) {
        MutableStateFlow(ExpenseDetailsUiState.NotFound)
    } else {
        combine(
            observeExpenseUseCase(expenseId),
            deleteStatus,
        ) { expense, status ->
            if (expense != null) {
                lastObservedExpense = expense
            }
            when {
                status == DeleteStatus.DELETED -> {
                    val cached = expense ?: lastObservedExpense
                    if (cached != null) {
                        ExpenseDetailsUiState.Content(expense = cached, deleted = true)
                    } else {
                        ExpenseDetailsUiState.NotFound
                    }
                }
                expense != null -> ExpenseDetailsUiState.Content(expense = expense, deleted = false)
                status == DeleteStatus.DELETING -> {
                    lastObservedExpense?.let {
                        ExpenseDetailsUiState.Content(expense = it, deleted = false)
                    } ?: ExpenseDetailsUiState.Loading
                }
                else -> ExpenseDetailsUiState.NotFound
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ExpenseDetailsUiState.Loading,
        )
    }

    fun deleteExpense() {
        val id = expenseId?.takeIf { it > 0L } ?: return
        if (deleteStatus.value != DeleteStatus.IDLE) return

        deleteStatus.value = DeleteStatus.DELETING
        viewModelScope.launch {
            try {
                deleteExpenseUseCase(id)
                deleteStatus.value = DeleteStatus.DELETED
            } catch (e: CancellationException) {
                deleteStatus.value = DeleteStatus.IDLE
                throw e
            } catch (_: Exception) {
                deleteStatus.value = DeleteStatus.IDLE
            }
        }
    }
}
