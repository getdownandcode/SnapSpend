package com.getdownandcode.snapspend.ui.dashboard

import com.getdownandcode.snapspend.domain.dashboard.CurrencyTotal
import com.getdownandcode.snapspend.domain.model.Expense

sealed interface DashboardUiState {
    data object Loading : DashboardUiState
    data object Empty : DashboardUiState
    data class Content(
        val totals: List<CurrencyTotal>,
        val selectedCurrencyCode: String,
        val showCurrencySelector: Boolean,
        val recentExpenses: List<Expense>,
    ) : DashboardUiState {
        val selectedTotal: CurrencyTotal?
            get() = totals.firstOrNull { it.currencyCode == selectedCurrencyCode }
    }
}
