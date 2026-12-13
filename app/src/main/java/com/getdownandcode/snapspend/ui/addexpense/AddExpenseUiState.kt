package com.getdownandcode.snapspend.ui.addexpense

import com.getdownandcode.snapspend.domain.money.SupportedCurrencies
import java.time.Instant

enum class AmountValidationError {
    BLANK,
    INVALID,
}

data class AddExpenseUiState(
    val amountInput: String = "",
    val merchantInput: String = "",
    val noteInput: String = "",
    val selectedCategory: String? = null,
    val currencyCode: String = SupportedCurrencies.DEFAULT_CURRENCY_CODE,
    val expenseDate: Instant? = null,
    val isEditMode: Boolean = false,
    val amountError: AmountValidationError? = null,
    val isMerchantError: Boolean = false,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val navigateBack: Boolean = false,
)
