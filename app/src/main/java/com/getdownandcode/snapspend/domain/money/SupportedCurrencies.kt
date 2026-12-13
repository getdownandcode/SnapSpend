package com.getdownandcode.snapspend.domain.money

import java.util.Locale

object SupportedCurrencies {
    val codes: List<String> = listOf(
        "INR", "USD", "EUR", "GBP", "JPY", "AUD", "CAD", "SGD", "AED", "CNY", "CHF", "NZD",
    )
    const val DEFAULT_CURRENCY_CODE = "INR"

    fun normalizeCodeOrNull(raw: String): String? {
        val normalized = raw.trim().uppercase(Locale.ROOT)
        return normalized.takeIf { resolveFractionDigits(it) != null }
    }

    fun normalizeCodeOrDefault(raw: String): String =
        normalizeCodeOrNull(raw) ?: DEFAULT_CURRENCY_CODE
}
