package com.getdownandcode.snapspend.domain.receipt

import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.money.MoneyParser
import com.getdownandcode.snapspend.domain.money.resolveFractionDigits
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

object ReceiptParser {
    private const val DEFAULT_CURRENCY_CODE = "INR"
    private const val MAX_ITEMS = 50

    private val WHITESPACE_REGEX = Regex("\\s+")
    private val DATE_REGEX = Regex("\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}")
    private val TIME_REGEX = Regex("\\d{1,2}:\\d{2}")
    private val MONEY_CANDIDATE_REGEX = Regex("\\d[\\d,]*(?:\\.\\d+)?")
    private val IDENTIFIER_TOKEN_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9-]{2,31}$")

    private val TRAILING_CURRENCY_REGEX = Regex(
        "(?:\\s+(?:INR|USD|EUR|GBP|JPY|RS\\.?)|\\s*[₹$€£¥])+$",
        RegexOption.IGNORE_CASE,
    )
    private val TRAILING_QTY_REGEX = Regex(
        "(?:^|\\s)(?:x|×)\\s*(\\d{1,3})\\s*$",
        RegexOption.IGNORE_CASE,
    )
    private val LEADING_QTY_REGEX = Regex(
        "^(\\d{1,3})\\s*(?:x|×)\\s+",
        RegexOption.IGNORE_CASE,
    )
    private val SHORT_DIGITS_REGEX = Regex("^\\d{1,3}$")

    private val TAX_WORD_REGEX = Regex("(?<![A-Z])TAX(?:ES)?(?![A-Z])")
    private val TIP_WORD_REGEX = Regex("(?<![A-Z])TIPS?(?![A-Z])")

    private val ISO_DATE_REGEX = Regex("\\b(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})\\b")
    private val NUMERIC_DMY_DATE_REGEX = Regex("\\b(\\d{1,2})[-/](\\d{1,2})[-/](\\d{2}|\\d{4})\\b")
    private val MONTH_NAME_DATE_REGEX = Regex(
        "\\b(\\d{1,2})[\\s.-](Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[\\s.,-]+(\\d{2}|\\d{4})\\b",
        RegexOption.IGNORE_CASE,
    )
    private val TIME_WITH_MERIDIEM_REGEX = Regex(
        "\\b(\\d{1,2}):(\\d{2})(?::(\\d{2}))?(?:\\s*([AaPp][Mm]))?\\b",
    )

    private val MONTH_ABBREVIATIONS = mapOf(
        "JAN" to 1,
        "FEB" to 2,
        "MAR" to 3,
        "APR" to 4,
        "MAY" to 5,
        "JUN" to 6,
        "JUL" to 7,
        "AUG" to 8,
        "SEP" to 9,
        "OCT" to 10,
        "NOV" to 11,
        "DEC" to 12,
    )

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

    private val SUBTOTAL_LABELS = listOf(
        "SUBTOTAL",
        "SUB TOTAL",
    )

    private val TRANSACTION_ID_LABELS = listOf(
        "TRANSACTION ID",
        "TRANS ID",
        "TXN ID",
        "TRANSACTION NO",
        "TXN NO",
        "REFERENCE NUMBER",
        "REFERENCE NO",
        "REF NO",
    )

    private val RECEIPT_NUMBER_LABELS = listOf(
        "ORDER NUMBER",
        "ORDER ID",
        "ORDER NO",
        "ORDER#",
        "BILL NUMBER",
        "BILL NO",
        "BILL#",
        "INVOICE NUMBER",
        "INVOICE NO",
        "INVOICE#",
        "RECEIPT NUMBER",
        "RECEIPT NO",
    )

    private val ITEM_EXCLUDED_SUBSTRINGS = listOf(
        "TOTAL",
        "SUBTOTAL",
        "SUB TOTAL",
        "CGST",
        "SGST",
        "IGST",
        "VAT",
        "GST",
        "DISCOUNT",
        "CHANGE",
        "TENDERED",
        "CASH RECEIVED",
        "BALANCE",
        "ROUND OFF",
        "AMOUNT DUE",
        "PAYABLE",
        "GRATUITY",
    )

    fun parse(rawText: String, currencyCode: String = DEFAULT_CURRENCY_CODE): ReceiptDetails {
        val normalizedCurrency = currencyCode.trim().uppercase(Locale.ROOT)
        val fractionDigits = resolveFractionDigits(normalizedCurrency)
        val effectiveCurrency: String
        val effectiveFractionDigits: Int
        if (fractionDigits != null) {
            effectiveCurrency = normalizedCurrency
            effectiveFractionDigits = fractionDigits
        } else {
            effectiveCurrency = DEFAULT_CURRENCY_CODE
            effectiveFractionDigits = resolveFractionDigits(DEFAULT_CURRENCY_CODE) ?: 2
        }

        val lines = rawText
            .lines()
            .map { it.trim().replace(WHITESPACE_REGEX, " ") }
            .filter { it.isNotEmpty() }
            .map { ReceiptLine(text = it, upper = it.uppercase(Locale.ROOT)) }

        val merchant = lines.firstOrNull { isValidMerchantLine(it) }?.text
        val totalAmountMinor = detectTotalAmountMinor(lines, effectiveCurrency)
        val subtotalAmountMinor = detectLastCandidateForLabels(lines, SUBTOTAL_LABELS, effectiveCurrency)
        val taxAmountMinor = detectTaxAmountMinor(lines, effectiveCurrency)
        val tipAmountMinor = detectTipAmountMinor(lines, effectiveCurrency)
        val transactionId = extractIdentifier(lines, TRANSACTION_ID_LABELS)
        val receiptNumber = extractIdentifier(lines, RECEIPT_NUMBER_LABELS)
        val paymentMethod = detectPaymentMethod(lines)
        val occurredAt = detectOccurredAt(lines)
        val items = extractLineItems(lines, effectiveCurrency, effectiveFractionDigits)

        return ReceiptDetails(
            merchant = merchant,
            totalAmountMinor = totalAmountMinor,
            subtotalAmountMinor = subtotalAmountMinor,
            taxAmountMinor = taxAmountMinor,
            tipAmountMinor = tipAmountMinor,
            transactionId = transactionId,
            receiptNumber = receiptNumber,
            paymentMethod = paymentMethod,
            occurredAt = occurredAt,
            currencyCode = effectiveCurrency,
            items = items,
            rawText = rawText,
        )
    }

    private fun isValidMerchantLine(line: ReceiptLine): Boolean {
        if (line.text.length !in 3..60) return false

        val firstChar = line.text.first()
        if (!firstChar.isLetter() || !firstChar.isUpperCase()) return false

        var letterCount = 0
        var digitCount = 0
        for (ch in line.text) {
            when {
                ch.isLetter() -> letterCount++
                ch.isDigit() -> digitCount++
            }
        }
        if (letterCount < 3 || letterCount * 10 <= (letterCount + digitCount) * 6) {
            return false
        }

        val headerCandidate = line.upper.trimEnd(':', '-', ' ')
        if (headerCandidate in HEADER_ONLY_LABELS) return false

        if (EXCLUDED_MERCHANT_TOKENS.any { token -> line.upper.contains(token) }) return false
        if (DATE_REGEX.containsMatchIn(line.text) || TIME_REGEX.containsMatchIn(line.text)) {
            return false
        }

        return true
    }

    private fun detectTotalAmountMinor(
        lines: List<ReceiptLine>,
        currencyCode: String,
    ): Long? {
        val eligibleLines = lines.filter { line ->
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

    private fun detectLastCandidateForLabels(
        lines: List<ReceiptLine>,
        labels: List<String>,
        currencyCode: String,
    ): Long? =
        lines
            .asReversed()
            .firstNotNullOfOrNull { line ->
                if (EXCLUDED_TOTAL_LINE_TOKENS.any { token -> line.upper.contains(token) }) {
                    return@firstNotNullOfOrNull null
                }
                if (labels.none { label -> line.upper.contains(label) }) {
                    return@firstNotNullOfOrNull null
                }
                extractCandidates(line.text, currencyCode, decimalOnly = false).lastOrNull()
            }

    private fun detectTaxAmountMinor(
        lines: List<ReceiptLine>,
        currencyCode: String,
    ): Long? {
        val eligibleLines = lines.filter { line ->
            EXCLUDED_TOTAL_LINE_TOKENS.none { token -> line.upper.contains(token) }
        }

        val totalTax = eligibleLines
            .asReversed()
            .firstNotNullOfOrNull { line ->
                if (!line.upper.contains("TOTAL TAX")) return@firstNotNullOfOrNull null
                extractCandidates(line.text, currencyCode, decimalOnly = false).lastOrNull()
            }
        if (totalTax != null) return totalTax

        var taxSum = 0L
        var foundAny = false
        for (line in eligibleLines) {
            if (line.upper.contains("TOTAL")) continue
            val isTaxLine = line.upper.contains("CGST") ||
                line.upper.contains("SGST") ||
                line.upper.contains("IGST") ||
                line.upper.contains("VAT") ||
                TAX_WORD_REGEX.containsMatchIn(line.upper)
            if (!isTaxLine) continue
            val candidate = extractCandidates(line.text, currencyCode, decimalOnly = false).lastOrNull()
            if (candidate != null) {
                taxSum += candidate
                foundAny = true
            }
        }
        return if (foundAny) taxSum else null
    }

    private fun detectTipAmountMinor(
        lines: List<ReceiptLine>,
        currencyCode: String,
    ): Long? =
        lines
            .asReversed()
            .firstNotNullOfOrNull { line ->
                if (EXCLUDED_TOTAL_LINE_TOKENS.any { token -> line.upper.contains(token) }) {
                    return@firstNotNullOfOrNull null
                }
                val isTipLine = TIP_WORD_REGEX.containsMatchIn(line.upper) ||
                    line.upper.contains("GRATUITY")
                if (!isTipLine) return@firstNotNullOfOrNull null
                extractCandidates(line.text, currencyCode, decimalOnly = false).lastOrNull()
            }

    private fun extractIdentifier(
        lines: List<ReceiptLine>,
        labels: List<String>,
    ): String? {
        for (line in lines) {
            for (label in labels) {
                val labelIndex = line.text.indexOf(label, ignoreCase = true)
                if (labelIndex < 0) continue
                val afterLabel = line.text
                    .substring(labelIndex + label.length)
                    .trimStart(':', '#', '-', '.', ' ')
                if (afterLabel.isEmpty()) continue
                val token = afterLabel
                    .split(WHITESPACE_REGEX)
                    .firstNotNullOfOrNull { rawToken ->
                        val cleaned = rawToken.trimStart('#')
                        cleaned.takeIf { IDENTIFIER_TOKEN_REGEX.matches(it) }
                    }
                if (token != null) return token
            }
        }
        return null
    }

    private fun detectPaymentMethod(lines: List<ReceiptLine>): String? {
        if (lines.isEmpty()) return null
        val combinedUpper = lines.joinToString(separator = "\n") { it.upper }
        return when {
            combinedUpper.contains("UPI") -> "UPI"
            combinedUpper.contains("VISA") -> "Visa"
            combinedUpper.contains("MASTERCARD") -> "Mastercard"
            combinedUpper.contains("MAESTRO") -> "Maestro"
            combinedUpper.contains("AMERICAN EXPRESS") || combinedUpper.contains("AMEX") -> "Amex"
            combinedUpper.contains("DEBIT CARD") -> "Debit card"
            combinedUpper.contains("CREDIT CARD") -> "Credit card"
            combinedUpper.contains("CARD") -> "Card"
            lines.any {
                it.upper.contains("CASH") &&
                    !it.upper.contains("MEMO") &&
                    !it.upper.contains("RECEIVED")
            } -> "Cash"
            else -> null
        }
    }

    private fun extractLineItems(
        lines: List<ReceiptLine>,
        currencyCode: String,
        fractionDigits: Int,
    ): List<ReceiptLineItem> {
        val items = mutableListOf<ReceiptLineItem>()
        for (line in lines) {
            if (items.size >= MAX_ITEMS) break
            if (isExcludedItemLine(line)) continue
            if (DATE_REGEX.containsMatchIn(line.text) || TIME_REGEX.containsMatchIn(line.text)) {
                continue
            }

            val parsedMatches = MONEY_CANDIDATE_REGEX
                .findAll(line.text)
                .mapNotNull { match ->
                    val cleaned = match.value.trimEnd(',')
                    val minor = MoneyParser.parseToMinorUnits(cleaned, currencyCode)
                        ?.takeIf { it > 0L }
                        ?: return@mapNotNull null
                    MoneyMatch(
                        range = match.range,
                        token = cleaned,
                        amountMinor = minor,
                    )
                }
                .toList()
            val lastMatch = parsedMatches.lastOrNull() ?: continue

            if (fractionDigits > 0 && !lastMatch.token.contains('.')) continue
            val suffix = line.text.substring(lastMatch.range.last + 1)
            if (suffix.any { it.isDigit() || it == '.' }) continue

            val rawNamePart = line.text
                .substring(0, lastMatch.range.first)
                .trim()
                .replace(TRAILING_CURRENCY_REGEX, "")
                .trim()
                .trimEnd('-', ':', ',', ' ')
            if (rawNamePart.isEmpty()) continue

            val (name, quantity) = extractNameAndQuantity(rawNamePart)
            if (!isValidItemName(name)) continue

            items.add(
                ReceiptLineItem(
                    name = name,
                    quantity = quantity,
                    amountMinor = lastMatch.amountMinor,
                ),
            )
        }
        return items
    }

    private fun isExcludedItemLine(line: ReceiptLine): Boolean {
        if (ITEM_EXCLUDED_SUBSTRINGS.any { token -> line.upper.contains(token) }) return true
        if (TAX_WORD_REGEX.containsMatchIn(line.upper)) return true
        if (TIP_WORD_REGEX.containsMatchIn(line.upper)) return true
        return false
    }

    private fun extractNameAndQuantity(namePart: String): Pair<String, Int?> {
        val trailingMatch = TRAILING_QTY_REGEX.find(namePart)
        if (trailingMatch != null) {
            val rawQty = trailingMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 }
            val strippedName = namePart.substring(0, trailingMatch.range.first)
                .trim()
                .trimEnd('-', ':', ',', ' ')
            return strippedName to rawQty
        }

        val leadingMatch = LEADING_QTY_REGEX.find(namePart)
        if (leadingMatch != null) {
            val rawQty = leadingMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 }
            val strippedName = namePart.substring(leadingMatch.range.last + 1)
                .trim()
                .trimEnd('-', ':', ',', ' ')
            return strippedName to rawQty
        }

        val tokens = namePart.split(WHITESPACE_REGEX)
        if (tokens.size >= 2 && SHORT_DIGITS_REGEX.matches(tokens.last())) {
            val rawQty = tokens.last().toIntOrNull()?.takeIf { it in 1..999 }
            val strippedName = tokens.dropLast(1)
                .joinToString(separator = " ")
                .trim()
                .trimEnd('-', ':', ',', ' ')
            return strippedName to rawQty
        }

        return namePart to null
    }

    private fun isValidItemName(name: String): Boolean {
        if (name.length !in 2..60) return false
        var letterCount = 0
        var digitCount = 0
        for (ch in name) {
            when {
                ch.isLetter() -> letterCount++
                ch.isDigit() -> digitCount++
            }
        }
        return letterCount >= 2 && letterCount * 10 > (letterCount + digitCount) * 5
    }

    private fun detectOccurredAt(lines: List<ReceiptLine>): Instant? {
        val zoneId = ZoneId.systemDefault()
        for (line in lines) {
            val localDate = parseDateInLine(line.text) ?: continue
            val localTime = parseTimeInLine(line.text) ?: LocalTime.MIDNIGHT
            return try {
                LocalDateTime.of(localDate, localTime).atZone(zoneId).toInstant()
            } catch (_: DateTimeException) {
                continue
            }
        }
        return null
    }

    private fun parseDateInLine(line: String): LocalDate? {
        for (match in ISO_DATE_REGEX.findAll(line)) {
            val year = match.groupValues[1].toIntOrNull() ?: continue
            val month = match.groupValues[2].toIntOrNull() ?: continue
            val day = match.groupValues[3].toIntOrNull() ?: continue
            tryCreateLocalDate(year, month, day)?.let { return it }
        }

        for (match in NUMERIC_DMY_DATE_REGEX.findAll(line)) {
            val first = match.groupValues[1].toIntOrNull() ?: continue
            val second = match.groupValues[2].toIntOrNull() ?: continue
            val year = expandYear(match.groupValues[3]) ?: continue
            val day: Int
            val month: Int
            if (second > 12 && first <= 12) {
                month = first
                day = second
            } else {
                day = first
                month = second
            }
            tryCreateLocalDate(year, month, day)?.let { return it }
        }

        for (match in MONTH_NAME_DATE_REGEX.findAll(line)) {
            val day = match.groupValues[1].toIntOrNull() ?: continue
            val month = MONTH_ABBREVIATIONS[match.groupValues[2].uppercase(Locale.ROOT)] ?: continue
            val year = expandYear(match.groupValues[3]) ?: continue
            tryCreateLocalDate(year, month, day)?.let { return it }
        }

        return null
    }

    private fun parseTimeInLine(line: String): LocalTime? {
        for (match in TIME_WITH_MERIDIEM_REGEX.findAll(line)) {
            val rawHour = match.groupValues[1].toIntOrNull() ?: continue
            val minute = match.groupValues[2].toIntOrNull() ?: continue
            val second = if (match.groupValues[3].isNotEmpty()) {
                match.groupValues[3].toIntOrNull() ?: continue
            } else {
                0
            }
            val meridiem = match.groupValues[4].uppercase(Locale.ROOT)
            val hour = when (meridiem) {
                "AM" -> {
                    if (rawHour !in 1..12) continue
                    if (rawHour == 12) 0 else rawHour
                }
                "PM" -> {
                    if (rawHour !in 1..12) continue
                    if (rawHour == 12) 12 else rawHour + 12
                }
                else -> rawHour
            }
            try {
                return LocalTime.of(hour, minute, second)
            } catch (_: DateTimeException) {
                continue
            }
        }
        return null
    }

    private fun expandYear(rawYear: String): Int? {
        val parsed = rawYear.toIntOrNull() ?: return null
        return when (rawYear.length) {
            4 -> parsed
            2 -> if (parsed <= 69) 2000 + parsed else 1900 + parsed
            else -> null
        }
    }

    private fun tryCreateLocalDate(year: Int, month: Int, day: Int): LocalDate? =
        try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            null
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

    private data class MoneyMatch(
        val range: IntRange,
        val token: String,
        val amountMinor: Long,
    )
}
