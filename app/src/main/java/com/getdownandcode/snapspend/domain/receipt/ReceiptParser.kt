package com.getdownandcode.snapspend.domain.receipt

import com.getdownandcode.snapspend.domain.model.ParsedReceipt
import com.getdownandcode.snapspend.domain.money.MoneyParser
import com.getdownandcode.snapspend.domain.money.resolveFractionDigits
import java.util.Locale

object ReceiptParser {
    private const val DEFAULT_CURRENCY_CODE = "INR"
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val DATE_REGEX = Regex("\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}")
    private val TIME_REGEX = Regex("\\d{1,2}:\\d{2}")
    private val MONEY_CANDIDATE_REGEX = Regex("\\d[\\d,]*(?:\\.\\d+)?")

    private val HEADER_ONLY_LABELS = setOf(
        "TAX INVOICE",
        "INVOICE",
        "RECEIPT",
        "CASH MEMO",
        "ESTIMATE",
        "BILL",
    )

    private val EXCLUDED_MERCHANT_TOKENS = listOf(
        "GSTIN",
        "FSSAI",
        "LICENSE",
        "LICENCE",
        "PHONE",
        "MOBILE",
        "EMAIL",
        "WWW.",
        "HTTP",
        "@",
        "%",
        "=",
    )

    private val EXCLUDED_TOTAL_LINE_TOKENS = listOf(
        "CHANGE",
        "TENDERED",
        "CASH RECEIVED",
        "DISCOUNT",
    )

    private val TOTAL_LABELS = listOf(
        "GRAND TOTAL",
        "TOTAL AMOUNT",
        "NET TOTAL",
        "AMOUNT DUE",
        "BALANCE DUE",
        "NET PAYABLE",
        "TOTAL PAYABLE",
        "AMOUNT PAYABLE",
        "PAYABLE AMOUNT",
        "TOTAL",
    )

    fun parse(rawText: String, currencyCode: String = DEFAULT_CURRENCY_CODE): ParsedReceipt {
        val normalizedCurrency = currencyCode.trim().uppercase(Locale.ROOT)
        val effectiveCurrency = if (resolveFractionDigits(normalizedCurrency) != null) {
            normalizedCurrency
        } else {
            DEFAULT_CURRENCY_CODE
        }

        val normalizedLines = rawText
            .lines()
            .map { it.trim().replace(WHITESPACE_REGEX, " ") }
            .filter { it.isNotEmpty() }

        val merchant = normalizedLines.firstOrNull(::isValidMerchantLine)
        val totalAmountMinor = detectTotalAmountMinor(normalizedLines, effectiveCurrency)

        return ParsedReceipt(
            merchant = merchant,
            totalAmountMinor = totalAmountMinor,
            currencyCode = effectiveCurrency,
            rawText = rawText,
        )
    }

    private fun isValidMerchantLine(line: String): Boolean {
        if (line.length !in 3..60) return false

        val firstChar = line.first()
        if (!firstChar.isLetter() || !firstChar.isUpperCase()) return false

        var letterCount = 0
        var digitCount = 0
        for (ch in line) {
            when {
                ch.isLetter() -> letterCount++
                ch.isDigit() -> digitCount++
            }
        }
        if (letterCount < 3 || letterCount * 10 <= (letterCount + digitCount) * 6) {
            return false
        }

        val upper = line.uppercase(Locale.ROOT)
        val headerCandidate = upper.trimEnd(':', '-', ' ')
        if (headerCandidate in HEADER_ONLY_LABELS) return false

        if (EXCLUDED_MERCHANT_TOKENS.any { token -> upper.contains(token) }) return false
        if (DATE_REGEX.containsMatchIn(line) || TIME_REGEX.containsMatchIn(line)) return false

        return true
    }

    private fun detectTotalAmountMinor(
        normalizedLines: List<String>,
        currencyCode: String,
    ): Long? {
        val eligibleLines = normalizedLines
            .map { line -> ReceiptLine(text = line, upper = line.uppercase(Locale.ROOT)) }
            .filter { line ->
                EXCLUDED_TOTAL_LINE_TOKENS.none { token -> line.upper.contains(token) }
            }

        for (label in TOTAL_LABELS) {
            val matched = eligibleLines
                .asReversed()
                .firstNotNullOfOrNull { line ->
                    if (!line.upper.contains(label)) return@firstNotNullOfOrNull null
                    if (label == "TOTAL" &&
                        (line.upper.contains("SUBTOTAL") || line.upper.contains("SUB TOTAL"))
                    ) {
                        return@firstNotNullOfOrNull null
                    }
                    extractCandidates(line.text, currencyCode, decimalOnly = false).lastOrNull()
                }
            if (matched != null) return matched
        }

        val amountMatched = eligibleLines
            .asReversed()
            .firstNotNullOfOrNull { line ->
                if (!line.upper.contains("AMOUNT") ||
                    line.upper.contains("TOTAL") ||
                    line.upper.contains("SUBTOTAL")
                ) {
                    return@firstNotNullOfOrNull null
                }
                extractCandidates(line.text, currencyCode, decimalOnly = false).lastOrNull()
            }
        if (amountMatched != null) return amountMatched

        var maxFallbackMinor: Long? = null
        for (line in eligibleLines) {
            val candidates = extractCandidates(line.text, currencyCode, decimalOnly = true)
            for (minor in candidates) {
                if (maxFallbackMinor == null || minor >= maxFallbackMinor) {
                    maxFallbackMinor = minor
                }
            }
        }
        return maxFallbackMinor
    }

    private fun extractCandidates(
        line: String,
        currencyCode: String,
        decimalOnly: Boolean,
    ): List<Long> =
        MONEY_CANDIDATE_REGEX
            .findAll(line)
            .mapNotNull { match ->
                val cleaned = match.value.trimEnd(',')
                if (decimalOnly && !cleaned.contains('.')) return@mapNotNull null
                MoneyParser.parseToMinorUnits(cleaned, currencyCode)?.takeIf { it > 0L }
            }
            .toList()

    private data class ReceiptLine(
        val text: String,
        val upper: String,
    )
}
