package com.getdownandcode.snapspend.ui.addexpense

import java.time.Instant

enum class AmountValidationError {
    BLANK,
    INVALID,
}

data class AddExpenseUiState(
    val amountInput: String = "",
    val merchantInput: String = "",
    val noteInput: String = "",
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
    val expenseDate: Instant? = null,
    val isEditMode: Boolean = false,
    val amountError: AmountValidationError? = null,
    val isMerchantError: Boolean = false,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val navigateBack: Boolean = false,
) {
    companion object {
        const val DEFAULT_CURRENCY_CODE = "INR"
    }
}
