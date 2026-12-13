package com.getdownandcode.snapspend.domain.model

import java.time.Instant
import kotlin.math.abs

data class ReceiptLineItem(
    val description: String,
    val quantityMilli: Long? = null,
    val unitPriceMinor: Long? = null,
    val lineTotalMinor: Long,
    val discountMinor: Long? = null,
)

data class ReceiptTaxLine(
    val name: String,
    val rateBasisPoints: Int? = null,
    val amountMinor: Long,
)

data class ReceiptDetails(
    val merchant: String?,
    val merchantAddress: String? = null,
    val merchantPhone: String? = null,
    val merchantTaxId: String? = null,
    val totalAmountMinor: Long?,
    val subtotalAmountMinor: Long? = null,
    val discountAmountMinor: Long? = null,
    val serviceChargeAmountMinor: Long? = null,
    val taxAmountMinor: Long? = null,
    val tipAmountMinor: Long? = null,
    val roundOffMinor: Long? = null,
    val transactionId: String? = null,
    val orderNumber: String? = null,
    val receiptNumber: String? = null,
    val tableNumber: String? = null,
    val cashier: String? = null,
    val paymentMethod: String? = null,
    val cardLast4: String? = null,
    val amountTenderedMinor: Long? = null,
    val changeGivenMinor: Long? = null,
    val occurredAt: Instant?,
    val currencyCode: String,
    val items: List<ReceiptLineItem>,
    val taxLines: List<ReceiptTaxLine> = emptyList(),
    val rawOcrText: String,
    val confidence: Map<String, Float> = emptyMap(),
)

/** Parses a decimal quantity string like `"0.5"` or `"2.25"` into milli units (500 / 2250). */
fun parseQuantityMilli(text: String): Long? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val parts = trimmed.split(".")
    if (parts.size > 2) return null
    val whole = parts[0].toLongOrNull() ?: return null
    if (whole < 0L || parts[0].length > 6) return null
    val fractionMilli = if (parts.size == 2) {
        val fraction = parts[1]
        if (fraction.isEmpty() || fraction.length > 3 || fraction.any { !it.isDigit() }) return null
        fraction.padEnd(3, '0').toLong()
    } else {
        0L
    }
    val milli = whole * 1000L + fractionMilli
    return milli.takeIf { it > 0L }
}

/** Formats milli quantity (`2000` → `"2"`, `500` → `"0.5"`, `2250` → `"2.25"`). */
fun formatQuantityMilli(milli: Long): String {
    val sign = if (milli < 0L) "-" else ""
    val absolute = abs(milli)
    val whole = absolute / 1000L
    val fraction = absolute % 1000L
    return if (fraction == 0L) {
        "$sign$whole"
    } else {
        val fractionText = fraction.toString().padStart(3, '0').trimEnd('0')
        "$sign$whole.$fractionText"
    }
}

/** Parses a percent string like `"2.5"` or `"2.5%"` into non-negative basis points (`250`). */
fun parseRateBasisPoints(raw: String): Int? {
    val trimmed = raw.trim().removeSuffix("%").trim()
    if (trimmed.isEmpty()) return null
    val parts = trimmed.split(".")
    if (parts.size > 2) return null
    val wholeText = parts[0]
    if (wholeText.isEmpty() || wholeText.length > 4 || wholeText.any { !it.isDigit() }) return null
    val whole = wholeText.toIntOrNull() ?: return null
    val fractionValue = if (parts.size == 2) {
        val fraction = parts[1]
        if (fraction.isEmpty() || fraction.length > 2 || fraction.any { !it.isDigit() }) return null
        fraction.padEnd(2, '0').toInt()
    } else {
        0
    }
    return whole * 100 + fractionValue
}

/** Formats basis points as a percent number (`250` → `"2.5"`, `1250` → `"12.5"`). */
fun formatRateBasisPoints(basisPoints: Int): String {
    val whole = basisPoints / 100
    val fraction = basisPoints % 100
    return if (fraction == 0) {
        whole.toString()
    } else {
        "$whole.${fraction.toString().padStart(2, '0').trimEnd('0')}"
    }
}
