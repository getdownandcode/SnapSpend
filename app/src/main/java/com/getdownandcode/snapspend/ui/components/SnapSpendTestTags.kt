package com.getdownandcode.snapspend.ui.components

object SnapSpendTestTags {
    const val EXPENSE_LIST = "expense_list"
    const val EMPTY_STATE = "empty_state"
    const val ADD_EXPENSE_FAB = "add_expense_fab"
    const val SCAN_RECEIPT_BUTTON = "scan_receipt_button"
    const val EMPTY_SCAN_RECEIPT_BUTTON = "empty_scan_receipt_button"
    const val EXPORT_ALL_EXPENSES_BUTTON = "export_all_expenses_button"
    const val CATEGORY_FILTER_ROW = "category_filter_row"
    const val EXPENSE_SEARCH_FIELD = "expense_search_field"
    const val CATEGORY_FILTER_ALL_CHIP = "category_filter_all_chip"
    const val EMPTY_FILTERED_EXPENSES = "empty_filtered_expenses"

    fun expenseItem(id: Long): String = "expense_item_$id"

    const val AMOUNT_FIELD = "amount_field"
    const val MERCHANT_FIELD = "merchant_field"
    const val NOTE_FIELD = "note_field"
    const val ADD_EXPENSE_CATEGORY_ROW = "add_expense_category_row"
    const val SAVE_EXPENSE_BUTTON = "save_expense_button"
    const val ADD_EXPENSE_ERROR = "add_expense_error"
    const val EXPENSE_DATE_TEXT = "expense_date_text"

    const val GRANT_CAMERA_PERMISSION_BUTTON = "grant_camera_permission_button"
    const val CAPTURE_RECEIPT_BUTTON = "capture_receipt_button"
    const val FLASH_TOGGLE_BUTTON = "flash_toggle_button"
    const val UPLOAD_IMAGE_BUTTON = "upload_image_button"
    const val USE_RECOGNIZED_TEXT_BUTTON = "use_recognized_text_button"
    const val SCAN_AGAIN_BUTTON = "scan_again_button"
    const val RECEIPT_SCAN_ERROR = "receipt_scan_error"

    const val EXPENSE_DETAILS_SCREEN = "expense_details_screen"
    const val EXPENSE_DETAILS_CATEGORY = "expense_details_category"
    const val EDIT_EXPENSE_BUTTON = "edit_expense_button"
    const val DELETE_EXPENSE_BUTTON = "delete_expense_button"
    const val RECEIPT_ITEMS_LIST = "receipt_items_list"
    const val RECEIPT_RAW_TEXT = "receipt_raw_text"
    const val EXPORT_RECEIPT_BUTTON = "export_receipt_button"
    const val EXPORT_CSV_BUTTON = "export_csv_button"
    const val EXPORT_PDF_BUTTON = "export_pdf_button"

    const val DASHBOARD_SCREEN = "dashboard_screen"
    const val CURRENCY_SELECTOR = "currency_selector"
    const val VIEW_ALL_EXPENSES_BUTTON = "view_all_expenses_button"
    const val CURRENCY_SELECTOR_BUTTON = "currency_selector_button"

    fun currencyChip(code: String): String = "currency_chip_$code"
    fun categoryChip(category: String): String = "category_chip_$category"
    fun categoryFilterChip(category: String): String = "category_filter_chip_$category"
}
