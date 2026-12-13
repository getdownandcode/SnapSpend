package com.getdownandcode.snapspend.domain.usecase

import com.getdownandcode.snapspend.domain.model.ExpenseCategories
import java.util.Locale

internal data class ValidatedExpenseFields(
    val currencyCode: String,
    val merchant: String,
    val note: String?,
    val category: String?,
)

internal fun validateAndNormalizeExpenseFields(
    amountMinor: Long,
    merchant: String,
    currencyCode: String,
    note: String?,
    category: String?,
): ValidatedExpenseFields {
    require(amountMinor > 0L) { "Expense amount must be positive" }
    val normalizedMerchant = merchant.trim()
    require(normalizedMerchant.isNotEmpty()) { "Merchant must not be blank" }
    val normalizedCurrency = currencyCode.trim().uppercase(Locale.ROOT)
    require(normalizedCurrency.length == 3 && normalizedCurrency.all { it in 'A'..'Z' }) {
        "Invalid currency code"
    }
    val normalizedNote = note?.trim()?.takeIf { it.isNotEmpty() }
    val normalizedCategory = ExpenseCategories.normalizeOrNull(category)
    return ValidatedExpenseFields(
        currencyCode = normalizedCurrency,
        merchant = normalizedMerchant,
        note = normalizedNote,
        category = normalizedCategory,
    )
}
