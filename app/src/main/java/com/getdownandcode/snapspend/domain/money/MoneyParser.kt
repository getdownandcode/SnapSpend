package com.getdownandcode.snapspend.domain.money

import java.util.Currency
import java.util.Locale

internal fun resolveFractionDigits(currencyCode: String): Int? {
    val normalized = currencyCode.trim().uppercase(Locale.ROOT)
    if (normalized.length != 3 || normalized.any { it !in 'A'..'Z' }) {
        return null
    }
    return try {
        val digits = Currency.getInstance(normalized).defaultFractionDigits
        digits.takeIf { it >= 0 }
    } catch (_: IllegalArgumentException) {
        null
    }
}

object MoneyParser {
    fun parseToMinorUnits(raw: String, currencyCode: String): Long? {
        val fractionDigits = resolveFractionDigits(currencyCode) ?: return null
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val dotIndex = trimmed.indexOf('.')
        val integerPartRaw: String
        val fractionPartRaw: String
        if (dotIndex >= 0) {
            if (trimmed.indexOf('.', startIndex = dotIndex + 1) >= 0) return null
            integerPartRaw = trimmed.substring(0, dotIndex)
            fractionPartRaw = trimmed.substring(dotIndex + 1)
            if (integerPartRaw.isEmpty() || fractionPartRaw.isEmpty()) return null
        } else {
            integerPartRaw = trimmed
            fractionPartRaw = ""
        }

        if (integerPartRaw.first() == ',' || integerPartRaw.last() == ',') return null
        val integerDigits = StringBuilder(integerPartRaw.length)
        var previousWasComma = false
        for (ch in integerPartRaw) {
            when (ch) {
                in '0'..'9' -> {
                    integerDigits.append(ch)
                    previousWasComma = false
                }
                ',' -> {
                    if (previousWasComma) return null
                    previousWasComma = true
                }
                else -> return null
            }
        }
        if (integerDigits.isEmpty()) return null

        if (fractionPartRaw.length > fractionDigits) return null
        for (ch in fractionPartRaw) {
            if (ch !in '0'..'9') return null
        }

        val paddedFraction = fractionPartRaw.padEnd(fractionDigits, '0')
        var result = 0L
        for (i in 0 until integerDigits.length) {
            val digit = integerDigits[i] - '0'
            if (result > (Long.MAX_VALUE - digit) / 10L) return null
            result = result * 10L + digit
        }
        for (i in 0 until paddedFraction.length) {
            val digit = paddedFraction[i] - '0'
            if (result > (Long.MAX_VALUE - digit) / 10L) return null
            result = result * 10L + digit
        }
        return result
    }
}
