package com.getdownandcode.snapspend.ui.navigation

object SnapSpendDestinations {
    const val DASHBOARD_ROUTE = "dashboard"
    const val EXPENSES_ROUTE = "expenses"
    const val SCAN_RECEIPT_ROUTE = "scan_receipt"
    const val ADD_EXPENSE_ROUTE = "add_expense"
    const val EXPENSE_ID_ARG = "expenseId"
    const val EDIT_EXPENSE_ROUTE = "edit_expense/{$EXPENSE_ID_ARG}"
    const val EXPENSE_DETAILS_ROUTE = "expense_details/{$EXPENSE_ID_ARG}"

    fun editExpenseRoute(id: Long): String = "edit_expense/$id"

    fun expenseDetailsRoute(id: Long): String = "expense_details/$id"
}
