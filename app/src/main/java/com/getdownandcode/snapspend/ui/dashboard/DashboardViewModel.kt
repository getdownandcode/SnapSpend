package com.getdownandcode.snapspend.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.dashboard.CurrencyTotal
import com.getdownandcode.snapspend.domain.dashboard.DashboardTotalsCalculator
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.money.SupportedCurrencies
import com.getdownandcode.snapspend.domain.usecase.ObserveExpensesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class DashboardViewModel @Inject constructor(
    observeExpensesUseCase: ObserveExpensesUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var selectedCurrencyCode: String? = null

    init {
        viewModelScope.launch {
            observeExpensesUseCase().collect { expenses ->
                _uiState.value = buildState(expenses)
            }
        }
    }

    fun onCurrencySelected(code: String) {
        val normalized = code.trim().uppercase(Locale.ROOT)
        val current = _uiState.value
        val content = current as? DashboardUiState.Content
        if (content != null && content.totals.none { it.currencyCode == normalized }) return
        selectedCurrencyCode = normalized
        if (content != null) {
            _uiState.value = content.copy(selectedCurrencyCode = normalized)
        }
    }

    private fun buildState(expenses: List<Expense>): DashboardUiState {
        if (expenses.isEmpty()) return DashboardUiState.Empty

        val totals = DashboardTotalsCalculator.compute(
            expenses = expenses,
            now = Instant.now(),
            zoneId = ZoneId.systemDefault(),
        )

        return DashboardUiState.Content(
            totals = totals,
            selectedCurrencyCode = resolveSelectedCurrencyCode(totals, selectedCurrencyCode),
            showCurrencySelector = totals.size > 1,
            recentExpenses = expenses.take(RECENT_EXPENSE_LIMIT),
        )
    }

    private fun resolveSelectedCurrencyCode(
        totals: List<CurrencyTotal>,
        lastSelectedCode: String?,
    ): String {
        val codes = totals.map { it.currencyCode }
        return when {
            lastSelectedCode != null && lastSelectedCode in codes -> lastSelectedCode
            SupportedCurrencies.DEFAULT_CURRENCY_CODE in codes ->
                SupportedCurrencies.DEFAULT_CURRENCY_CODE
            else -> codes.firstOrNull() ?: SupportedCurrencies.DEFAULT_CURRENCY_CODE
        }
    }

    private companion object {
        const val RECENT_EXPENSE_LIMIT = 5
    }
}
