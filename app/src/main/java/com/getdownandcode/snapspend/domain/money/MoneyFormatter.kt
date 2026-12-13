package com.getdownandcode.snapspend.domain.money

import kotlin.math.abs

object MoneyFormatter {
    private const val DEFAULT_FALLBACK_FRACTION_DIGITS = 2

    fun formatAmount(minorUnits: Long, currencyCode: String): String =
        formatInternal(minorUnits = minorUnits, currencyCode = currencyCode, groupThousands = true)

    /**
     * Plain machine-readable amount for export (`1234.50`, `-95.00`): same fraction
     * digits as [formatAmount] but no grouping separators or currency symbols, so
     * spreadsheets and AI tools parse it as a number.
     */
    fun formatPlainAmount(minorUnits: Long, currencyCode: String): String =
        formatInternal(minorUnits = minorUnits, currencyCode = currencyCode, groupThousands = false)

    private fun formatInternal(
        minorUnits: Long,
        currencyCode: String,
        groupThousands: Boolean,
    ): String {
        val fractionDigits = resolveFractionDigits(currencyCode) ?: DEFAULT_FALLBACK_FRACTION_DIGITS
        val isNegative = minorUnits < 0L
        val digits = if (minorUnits == Long.MIN_VALUE) {
            "9223372036854775808"
        } else {
            abs(minorUnits).toString()
        }

        val integerPart: String
        val fractionPart: String
        if (fractionDigits == 0) {
            integerPart = digits
            fractionPart = ""
        } else {
            val padded = digits.padStart(fractionDigits + 1, '0')
            val splitIndex = padded.length - fractionDigits
            integerPart = padded.substring(0, splitIndex)
            fractionPart = padded.substring(splitIndex)
        }

        val formattedInteger = if (groupThousands) groupByThree(integerPart) else integerPart
        return buildString {
            if (isNegative) append('-')
            append(formattedInteger)
            if (fractionDigits > 0) {
                append('.')
                append(fractionPart)
            }
        }
    }

    private fun groupByThree(integerDigits: String): String {
        if (integerDigits.length <= 3) return integerDigits
        val sb = StringBuilder(integerDigits.length + (integerDigits.length - 1) / 3)
        var count = 0
        for (i in integerDigits.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) {
                sb.append(',')
            }
            sb.append(integerDigits[i])
            count++
        }
        return sb.reverse().toString()
    }
}
