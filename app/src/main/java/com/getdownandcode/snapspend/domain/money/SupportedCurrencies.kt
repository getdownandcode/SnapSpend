package com.getdownandcode.snapspend.domain.money

object SupportedCurrencies {
    val codes: List<String> = listOf(
        "INR", "USD", "EUR", "GBP", "JPY", "AUD", "CAD", "SGD", "AED", "CNY", "CHF", "NZD",
    )
    const val DEFAULT_CURRENCY_CODE = "INR"
}
