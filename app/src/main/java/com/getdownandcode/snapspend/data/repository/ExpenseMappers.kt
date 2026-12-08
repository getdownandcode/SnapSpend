package com.getdownandcode.snapspend.data.repository

import com.getdownandcode.snapspend.data.local.ExpenseEntity
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import java.time.Instant
import java.util.Currency
import java.util.Locale

private const val FALLBACK_CURRENCY_CODE = "INR"

private fun sanitizeCurrencyCode(raw: String): String {
    val normalized = raw.trim().uppercase(Locale.ROOT)
    if (normalized.length != 3 || normalized.any { it !in 'A'..'Z' }) {
        return FALLBACK_CURRENCY_CODE
    }
    return try {
        val digits = Currency.getInstance(normalized).defaultFractionDigits
        if (digits >= 0) normalized else FALLBACK_CURRENCY_CODE
    } catch (_: IllegalArgumentException) {
        FALLBACK_CURRENCY_CODE
    }
}

fun ExpenseEntity.toDomain(): Expense = Expense(
    id = id,
    amountMinor = amountMinor,
    currencyCode = sanitizeCurrencyCode(currencyCode),
    merchant = merchant,
    note = note,
    occurredAt = Instant.ofEpochMilli(occurredAtEpochMillis),
)

fun NewExpense.toEntity(createdAtEpochMillis: Long): ExpenseEntity = ExpenseEntity(
    amountMinor = amountMinor,
    currencyCode = sanitizeCurrencyCode(currencyCode),
    merchant = merchant.trim(),
    note = note?.trim()?.takeIf { it.isNotEmpty() },
    occurredAtEpochMillis = occurredAt.toEpochMilli(),
    createdAtEpochMillis = createdAtEpochMillis,
)
