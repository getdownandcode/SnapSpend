package com.getdownandcode.snapspend.ui.navigation

import android.net.Uri

object SnapSpendDestinations {
    const val DASHBOARD_ROUTE = "dashboard"
    const val EXPENSES_ROUTE = "expenses"
    const val SCAN_RECEIPT_ROUTE = "scan_receipt"
    const val SCAN_RECEIPT_ARG_AUTO_PICK = "autopick"
    const val SCAN_RECEIPT_ROUTE_PATTERN =
        "$SCAN_RECEIPT_ROUTE?$SCAN_RECEIPT_ARG_AUTO_PICK={$SCAN_RECEIPT_ARG_AUTO_PICK}"
    const val ADD_EXPENSE_ROUTE = "add_expense"
    const val EXPENSE_ID_ARG = "expenseId"
    const val EDIT_EXPENSE_ROUTE = "edit_expense/{$EXPENSE_ID_ARG}"
    const val EXPENSE_DETAILS_ROUTE = "expense_details/{$EXPENSE_ID_ARG}"

    fun scanReceiptRoute(autoPick: Boolean = false): String =
        "$SCAN_RECEIPT_ROUTE?$SCAN_RECEIPT_ARG_AUTO_PICK=${Uri.encode(autoPick.toString())}"

    fun editExpenseRoute(id: Long): String = "edit_expense/$id"

    fun expenseDetailsRoute(id: Long): String = "expense_details/$id"
}
