package com.getdownandcode.snapspend.ui.navigation

import android.net.Uri

object SnapSpendDestinations {
    const val EXPENSES_ROUTE = "expenses"
    const val SCAN_RECEIPT_ROUTE = "scan_receipt"
    const val ADD_EXPENSE_ROUTE = "add_expense"
    const val NOTE_ARG = "note"
    const val MERCHANT_ARG = "merchant"
    const val AMOUNT_ARG = "amount"
    const val CURRENCY_ARG = "currency"
    const val ADD_EXPENSE_ROUTE_PATTERN =
        "$ADD_EXPENSE_ROUTE?$NOTE_ARG={$NOTE_ARG}&$MERCHANT_ARG={$MERCHANT_ARG}&$AMOUNT_ARG={$AMOUNT_ARG}&$CURRENCY_ARG={$CURRENCY_ARG}"

    fun addExpenseRoute(
        note: String,
        merchant: String?,
        totalAmountMinor: Long?,
        currencyCode: String,
    ): String =
        "$ADD_EXPENSE_ROUTE?$NOTE_ARG=${Uri.encode(note)}" +
            "&$MERCHANT_ARG=${Uri.encode(merchant.orEmpty())}" +
            "&$AMOUNT_ARG=${totalAmountMinor ?: -1L}" +
            "&$CURRENCY_ARG=${Uri.encode(currencyCode)}"
}
