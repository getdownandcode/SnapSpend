package com.getdownandcode.snapspend.ui.components

object SnapSpendTestTags {
    const val EXPENSE_LIST = "expense_list"
    const val EMPTY_STATE = "empty_state"
    const val ADD_EXPENSE_FAB = "add_expense_fab"

    fun expenseItem(id: Long): String = "expense_item_$id"

    const val AMOUNT_FIELD = "amount_field"
    const val MERCHANT_FIELD = "merchant_field"
    const val NOTE_FIELD = "note_field"
    const val SAVE_EXPENSE_BUTTON = "save_expense_button"
    const val ADD_EXPENSE_ERROR = "add_expense_error"
}
