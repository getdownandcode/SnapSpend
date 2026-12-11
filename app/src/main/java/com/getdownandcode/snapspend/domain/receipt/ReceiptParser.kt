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
    private const val LOOKAHEAD_LINES = 2
    private const val MERCHANT_HEADER_LINE_LIMIT = 10

    private val WHITESPACE_REGEX = Regex("\\s+")
    private val DATE_REGEX = Regex("\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}")
    private val TIME_REGEX = Regex("\\d{1,2}:\\d{2}")
    private val MONEY_CANDIDATE_REGEX = Regex("\\d[\\d,]*(?:\\.\\d+)?")
    private val IDENTIFIER_TOKEN_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9-]{2,31}$")

    private val TRAILING_CURRENCY_REGEX = Regex(
        "(?:\\s+(?:INR|USD|EUR|GBP|JPY|RS\\.?)|\\s*[₹$€£¥])+$",
        RegexOption.IGNORE_CASE,
    )
    private val PRICE_AT_END_REGEX = Regex(
        "(?:^|\\s)((?:[₹$€£¥]|(?:INR|USD|EUR|GBP|JPY|RS\\.?)\\s+)?)(\\d[\\d,]*(?:\\.\\d+)?)\\s*$",
        RegexOption.IGNORE_CASE,
    )
    private val TRAILING_QTY_REGEX = Regex(
        "(?:^|\\s)(?:x|×)\\s*(\\d{1,3})\\s*$",
        RegexOption.IGNORE_CASE,
    )
    private val TRAILING_QTY_SUFFIX_X_REGEX = Regex(
        "(?:^|\\s)(\\d{1,3})\\s*(?:x|×)\\s*$",
        RegexOption.IGNORE_CASE,
    )
    private val LEADING_QTY_REGEX = Regex(
        "^(\\d{1,3})\\s*(?:x|×)\\s+",
        RegexOption.IGNORE_CASE,
    )
    private val SHORT_DIGITS_REGEX = Regex("^\\d{1,3}$")

    private val TAX_WORD_REGEX = Regex("(?<![A-Z])TAX(?:ES)?(?![A-Z])")
    private val TIP_WORD_REGEX = Regex("(?<![A-Z])TIPS?(?![A-Z])")
    private val ROUND_TOKEN_REGEX = Regex("(?<![A-Z])ROUND(?![A-Z])")
    private val OFF_TOKEN_REGEX = Regex("(?<![A-Z])OFF(?![A-Z])")
    private val ROUNDOFF_TOKEN_REGEX = Regex("(?<![A-Z])ROUND[\\s-]*OFF(?![A-Z])")
    private val GRAND_TOKEN_REGEX = Regex("(?<![A-Z])GRAND(?![A-Z])")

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
        "PAID",
        "WELCOME",
    )

    private val NON_ITEM_METADATA_TOKENS = listOf(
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

    private val EXCLUDED_MERCHANT_TOKENS = NON_ITEM_METADATA_TOKENS + listOf(
        "TOTAL",
        "SUBTOTAL",
        "SUB TOTAL",
        "QTY",
        "GRAND",
        "DISCOUNT",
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

    fun parseOcrLines(
        lines: List<OcrLine>,
        currencyCode: String = DEFAULT_CURRENCY_CODE,
    ): ReceiptDetails {
        val (effectiveCurrency, effectiveFractionDigits) = resolveEffectiveCurrency(currencyCode)
        val logicalLines = reconstructLogicalLines(lines)
        val rawText = logicalLines.joinToString(separator = "\n") { it.text }
        return parseLogicalLines(
            logicalLines = logicalLines,
            rawText = rawText,
            effectiveCurrency = effectiveCurrency,
            effectiveFractionDigits = effectiveFractionDigits,
        )
    }

    fun parse(rawText: String, currencyCode: String = DEFAULT_CURRENCY_CODE): ReceiptDetails {
        val wrappedLines = rawText.lines().map { text ->
            OcrLine(text = text, left = 0, top = 0, right = 0, bottom = 0)
        }
        return parseOcrLines(lines = wrappedLines, currencyCode = currencyCode).copy(rawText = rawText)
    }

    private fun parseLogicalLines(
        logicalLines: List<ReceiptLine>,
        rawText: String,
        effectiveCurrency: String,
        effectiveFractionDigits: Int,
    ): ReceiptDetails {
        val merchantLine = logicalLines
            .take(MERCHANT_HEADER_LINE_LIMIT)
            .filter { isValidMerchantLine(it) }
            .maxByOrNull { it.height }
        val merchant = merchantLine?.text

        val subtotalAmountMinor = detectSubtotalAmountMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val taxAmountMinor = detectTaxAmountMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val tipAmountMinor = detectTipAmountMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val discountAmountMinor = detectDiscountAmountMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val roundOffMinor = detectRoundOffMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val labelledTotal = detectTotalAmountMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val transactionId = extractIdentifier(logicalLines, TRANSACTION_ID_LABELS)
        val receiptNumber = extractIdentifier(logicalLines, RECEIPT_NUMBER_LABELS)
        val paymentMethod = detectPaymentMethod(logicalLines)
        val occurredAt = detectOccurredAt(logicalLines)

        val perLineItems = extractLineItems(logicalLines, effectiveCurrency, effectiveFractionDigits)
        val sectionItems = extractSectionLineItems(
            lines = logicalLines,
            merchantLine = merchantLine,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val items = sectionItems.ifEmpty { perLineItems }

        val totalAmountMinor = reconcileTotalAmountMinor(
            labelledTotal = labelledTotal,
            subtotalAmountMinor = subtotalAmountMinor,
            items = items,
            taxAmountMinor = taxAmountMinor,
            tipAmountMinor = tipAmountMinor,
            discountAmountMinor = discountAmountMinor,
            roundOffMinor = roundOffMinor,
        )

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
            discountAmountMinor = discountAmountMinor,
            roundOffMinor = roundOffMinor,
        )
    }

    private fun resolveEffectiveCurrency(currencyCode: String): Pair<String, Int> {
        val normalized = currencyCode.trim().uppercase(Locale.ROOT)
        val fractionDigits = resolveFractionDigits(normalized)
        return if (fractionDigits != null) {
            normalized to fractionDigits
        } else {
            DEFAULT_CURRENCY_CODE to (resolveFractionDigits(DEFAULT_CURRENCY_CODE) ?: 2)
        }
    }

    private fun reconstructLogicalLines(lines: List<OcrLine>): List<ReceiptLine> {
        val cleaned = lines
            .flatMap { line ->
                line.text.lines().mapNotNull { subLine ->
                    val normalizedText = subLine.trim().replace(WHITESPACE_REGEX, " ")
                    if (normalizedText.isEmpty()) {
                        null
                    } else {
                        line.copy(text = normalizedText)
                    }
                }
            }
            .sortedWith(compareBy({ it.top }, { it.left }))

        if (cleaned.isEmpty()) return emptyList()

        val result = mutableListOf<ReceiptLine>()
        val currentRow = mutableListOf<OcrLine>()
        var bandMinTop = 0
        var bandMaxBottom = 0

        for (segment in cleaned) {
            if (currentRow.isEmpty()) {
                currentRow.add(segment)
                bandMinTop = segment.top
                bandMaxBottom = segment.bottom
                continue
            }

            val bandHeight = (bandMaxBottom - bandMinTop).coerceAtLeast(0)
            val segmentHeight = (segment.bottom - segment.top).coerceAtLeast(0)
            val smallerHeight = minOf(bandHeight, segmentHeight)
            val overlap = minOf(bandMaxBottom, segment.bottom) - maxOf(bandMinTop, segment.top)
            val overlapsEnough = smallerHeight > 0 &&
                overlap > 0 &&
                overlap.toLong() * 10L > smallerHeight.toLong() * 3L

            if (overlapsEnough) {
                currentRow.add(segment)
                bandMinTop = minOf(bandMinTop, segment.top)
                bandMaxBottom = maxOf(bandMaxBottom, segment.bottom)
            } else {
                result.add(buildLogicalLine(currentRow, bandMinTop, bandMaxBottom))
                currentRow.clear()
                currentRow.add(segment)
                bandMinTop = segment.top
                bandMaxBottom = segment.bottom
            }
        }

        if (currentRow.isNotEmpty()) {
            result.add(buildLogicalLine(currentRow, bandMinTop, bandMaxBottom))
        }
        return result
    }

    private fun buildLogicalLine(
        segments: List<OcrLine>,
        minTop: Int,
        maxBottom: Int,
    ): ReceiptLine {
        val joinedText = segments
            .sortedBy { it.left }
            .joinToString(separator = " ") { it.text }
            .trim()
            .replace(WHITESPACE_REGEX, " ")
        val upper = joinedText.uppercase(Locale.ROOT)
        return ReceiptLine(
            text = joinedText,
            upper = upper,
            totalLabelUpper = normalizeTotalLabelText(upper),
            height = (maxBottom - minTop).coerceAtLeast(0),
        )
    }

    private fun normalizeTotalLabelText(upper: String): String =
        upper.replace("TOTAI", "TOTAL").replace("T0TAL", "TOTAL")

    private fun isHeaderOnlyLabel(line: ReceiptLine): Boolean =
        line.upper.trimEnd(':', '-', ' ') in HEADER_ONLY_LABELS

    private fun isItemTableHeader(line: ReceiptLine): Boolean =
        line.upper.contains("QTY") && line.upper.contains("AMOUNT")

    private fun isRoundOffLabel(upper: String): Boolean =
        ROUNDOFF_TOKEN_REGEX.containsMatchIn(upper) ||
            (ROUND_TOKEN_REGEX.containsMatchIn(upper) && OFF_TOKEN_REGEX.containsMatchIn(upper))

    private fun isIndividualTaxLabel(line: ReceiptLine): Boolean =
        !isHeaderOnlyLabel(line) &&
            (line.upper.contains("CGST") ||
                line.upper.contains("SGST") ||
                line.upper.contains("IGST") ||
                line.upper.contains("VAT") ||
                TAX_WORD_REGEX.containsMatchIn(line.upper))

    private fun isLabelLine(line: ReceiptLine): Boolean {
        if (isHeaderOnlyLabel(line)) return true
        if (EXCLUDED_TOTAL_LINE_TOKENS.any { line.upper.contains(it) }) return true
        if (TOTAL_LABELS.any { line.totalLabelUpper.contains(it) }) return true
        if (SUBTOTAL_LABELS.any { line.totalLabelUpper.contains(it) }) return true
        if (line.totalLabelUpper.contains("TOTAL") ||
            line.totalLabelUpper.contains("SUBTOTAL") ||
            line.totalLabelUpper.contains("SUB TOTAL")
        ) {
            return true
        }
        if (line.upper.contains("AMOUNT") ||
            line.upper.contains("PAYABLE") ||
            line.upper.contains("BALANCE")
        ) {
            return true
        }
        if (isIndividualTaxLabel(line)) return true
        if (TIP_WORD_REGEX.containsMatchIn(line.upper) || line.upper.contains("GRATUITY")) return true
        if (isRoundOffLabel(line.upper)) return true
        return false
    }

    private fun isSummaryLabelLine(line: ReceiptLine): Boolean {
        if (isHeaderOnlyLabel(line)) return false
        return line.totalLabelUpper.contains("SUBTOTAL") ||
            line.totalLabelUpper.contains("SUB TOTAL") ||
            line.totalLabelUpper.contains("TOTAL") ||
            GRAND_TOKEN_REGEX.containsMatchIn(line.upper) ||
            line.upper.contains("DISCOUNT") ||
            isIndividualTaxLabel(line) ||
            isRoundOffLabel(line.upper)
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

        if (isHeaderOnlyLabel(line)) return false
        if (EXCLUDED_MERCHANT_TOKENS.any { token -> line.upper.contains(token) }) return false
        if (DATE_REGEX.containsMatchIn(line.text) || TIME_REGEX.containsMatchIn(line.text)) {
            return false
        }

        return true
    }

    private fun detectTotalAmountMinor(
        lines: List<ReceiptLine>,
        currencyCode: String,
        fractionDigits: Int,
    ): Long? {
        for (label in TOTAL_LABELS) {
            val matched = findMatchForMatchingLines(
                lines = lines,
                currencyCode = currencyCode,
                fractionDigits = fractionDigits,
                reversed = true,
            ) { line ->
                if (EXCLUDED_TOTAL_LINE_TOKENS.any { line.upper.contains(it) }) return@findMatchForMatchingLines false
                if (!line.totalLabelUpper.contains(label)) return@findMatchForMatchingLines false
                if (label == "TOTAL" &&
                    (line.totalLabelUpper.contains("SUBTOTAL") || line.totalLabelUpper.contains("SUB TOTAL"))
                ) {
                    return@findMatchForMatchingLines false
                }
                true
            }
            if (matched != null) return matched.match.amountMinor
        }

        val amountMatched = findMatchForMatchingLines(
            lines = lines,
            currencyCode = currencyCode,
            fractionDigits = fractionDigits,
            reversed = true,
        ) { line ->
            EXCLUDED_TOTAL_LINE_TOKENS.none { line.upper.contains(it) } &&
                !isHeaderOnlyLabel(line) &&
                !isItemTableHeader(line) &&
                line.upper.contains("AMOUNT") &&
                !line.totalLabelUpper.contains("TOTAL") &&
                !line.totalLabelUpper.contains("SUBTOTAL")
        }
        if (amountMatched != null) return amountMatched.match.amountMinor

        var maxFallbackMinor: Long? = null
        for (line in lines) {
            if (EXCLUDED_TOTAL_LINE_TOKENS.any { line.upper.contains(it) }) continue
            val candidates = extractCandidateMatches(line.text, currencyCode, decimalOnly = true)
            for (candidate in candidates) {
                if (maxFallbackMinor == null || candidate.amountMinor >= maxFallbackMinor) {
                    maxFallbackMinor = candidate.amountMinor
                }
            }
        }
        return maxFallbackMinor
    }

    private fun detectSubtotalAmountMinor(
        lines: List<ReceiptLine>,
        currencyCode: String,
        fractionDigits: Int,
    ): Long? =
        findMatchForMatchingLines(
            lines = lines,
            currencyCode = currencyCode,
            fractionDigits = fractionDigits,
            reversed = true,
        ) { line ->
            EXCLUDED_TOTAL_LINE_TOKENS.none { line.upper.contains(it) } &&
                SUBTOTAL_LABELS.any { label -> line.totalLabelUpper.contains(label) }
        }?.match?.amountMinor

    private fun detectTaxAmountMinor(
        lines: List<ReceiptLine>,
        currencyCode: String,
        fractionDigits: Int,
    ): Long? {
        val totalTax = findMatchForMatchingLines(
            lines = lines,
            currencyCode = currencyCode,
            fractionDigits = fractionDigits,
            reversed = true,
        ) { line ->
            EXCLUDED_TOTAL_LINE_TOKENS.none { line.upper.contains(it) } &&
                line.totalLabelUpper.contains("TOTAL TAX")
        }
        if (totalTax != null) return totalTax.match.amountMinor

        var taxSum = 0L
        var foundAny = false
        for (index in lines.indices) {
            val line = lines[index]
            if (EXCLUDED_TOTAL_LINE_TOKENS.any { line.upper.contains(it) }) continue
            if (line.totalLabelUpper.contains("TOTAL")) continue
            if (!isIndividualTaxLabel(line)) continue

            val sameLine = extractCandidateMatches(line.text, currencyCode, decimalOnly = false)
                .lastOrNull()
            val candidate = sameLine ?: findLookaheadCandidate(
                lines = lines,
                labelIndex = index,
                currencyCode = currencyCode,
                fractionDigits = fractionDigits,
            )?.match
            if (candidate != null) {
                taxSum += candidate.amountMinor
                foundAny = true
            }
        }
        return if (foundAny) taxSum else null
    }

    private fun detectTipAmountMinor(
        lines: List<ReceiptLine>,
        currencyCode: String,
        fractionDigits: Int,
    ): Long? =
        findMatchForMatchingLines(
            lines = lines,
            currencyCode = currencyCode,
            fractionDigits = fractionDigits,
            reversed = true,
        ) { line ->
            EXCLUDED_TOTAL_LINE_TOKENS.none { line.upper.contains(it) } &&
                (TIP_WORD_REGEX.containsMatchIn(line.upper) || line.upper.contains("GRATUITY"))
        }?.match?.amountMinor

    private fun detectDiscountAmountMinor(
        lines: List<ReceiptLine>,
        currencyCode: String,
        fractionDigits: Int,
    ): Long? =
        findMatchForMatchingLines(
            lines = lines,
            currencyCode = currencyCode,
            fractionDigits = fractionDigits,
            reversed = true,
        ) { line ->
            line.upper.contains("DISCOUNT")
        }?.match?.amountMinor?.let { -it }

    private fun detectRoundOffMinor(
        lines: List<ReceiptLine>,
        currencyCode: String,
        fractionDigits: Int,
    ): Long? {
        val matched = findMatchForMatchingLines(
            lines = lines,
            currencyCode = currencyCode,
            fractionDigits = fractionDigits,
            reversed = true,
        ) { line ->
            isRoundOffLabel(line.upper)
        } ?: return null

        val isNegative = hasNegativeSignBeforeMatch(matched.lineText, matched.match.range.first)
        return if (isNegative) -matched.match.amountMinor else matched.match.amountMinor
    }

    private fun hasNegativeSignBeforeMatch(lineText: String, matchStart: Int): Boolean {
        var prefix = lineText.substring(0, matchStart).trimEnd()
        while (prefix.isNotEmpty()) {
            val strippedCurrency = prefix
                .replace(TRAILING_CURRENCY_REGEX, "")
                .trimEnd()
            if (strippedCurrency == prefix) break
            prefix = strippedCurrency
        }
        val lastChar = prefix.lastOrNull() ?: return false
        return lastChar == '-' || lastChar == '−'
    }

    private fun reconcileTotalAmountMinor(
        labelledTotal: Long?,
        subtotalAmountMinor: Long?,
        items: List<ReceiptLineItem>,
        taxAmountMinor: Long?,
        tipAmountMinor: Long?,
        discountAmountMinor: Long?,
        roundOffMinor: Long?,
    ): Long? {
        val hasBase = subtotalAmountMinor != null || items.isNotEmpty()
        val hasAdjustment = discountAmountMinor != null || roundOffMinor != null
        if (!hasBase || !hasAdjustment) return labelledTotal

        val base = subtotalAmountMinor ?: items.sumOf { it.amountMinor }
        val computed = base +
            (taxAmountMinor ?: 0L) +
            (tipAmountMinor ?: 0L) +
            (discountAmountMinor ?: 0L) +
            (roundOffMinor ?: 0L)
        return if (computed > 0L && (labelledTotal == null || labelledTotal < computed / 2L)) {
            computed
        } else {
            labelledTotal
        }
    }

    private fun findMatchForMatchingLines(
        lines: List<ReceiptLine>,
        currencyCode: String,
        fractionDigits: Int,
        reversed: Boolean,
        predicate: (ReceiptLine) -> Boolean,
    ): MatchedAmount? {
        val indices = if (reversed) lines.indices.reversed() else lines.indices
        for (index in indices) {
            val line = lines[index]
            if (!predicate(line)) continue
            val sameLine = extractCandidateMatches(line.text, currencyCode, decimalOnly = false)
                .lastOrNull()
            if (sameLine != null) {
                return MatchedAmount(lineText = line.text, match = sameLine)
            }
        }
        for (index in indices) {
            val line = lines[index]
            if (!predicate(line)) continue
            val lookahead = findLookaheadCandidate(lines, index, currencyCode, fractionDigits)
            if (lookahead != null) {
                return lookahead
            }
        }
        return null
    }

    private fun findLookaheadCandidate(
        lines: List<ReceiptLine>,
        labelIndex: Int,
        currencyCode: String,
        fractionDigits: Int,
    ): MatchedAmount? {
        val maxIndex = minOf(labelIndex + LOOKAHEAD_LINES, lines.lastIndex)
        for (nextIndex in (labelIndex + 1)..maxIndex) {
            val candidateLine = lines[nextIndex]
            if (isLabelLine(candidateLine)) continue
            val match = extractCandidateMatches(
                line = candidateLine.text,
                currencyCode = currencyCode,
                decimalOnly = fractionDigits > 0,
            ).firstOrNull()
            if (match != null) {
                return MatchedAmount(lineText = candidateLine.text, match = match)
            }
        }
        return null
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
            combinedUpper.contains("ONLINE") -> "Online"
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

            val lastMatch = findTrailingAmountMatch(line.text, currencyCode, fractionDigits) ?: continue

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

    private fun extractSectionLineItems(
        lines: List<ReceiptLine>,
        merchantLine: ReceiptLine?,
        currencyCode: String,
        fractionDigits: Int,
    ): List<ReceiptLineItem> {
        if (lines.isEmpty()) return emptyList()

        val qtyAmountHeaderIndex = lines.indexOfFirst { isItemTableHeader(it) }
        val startIndex: Int
        val endIndex: Int
        if (qtyAmountHeaderIndex >= 0) {
            startIndex = qtyAmountHeaderIndex + 1
            endIndex = (startIndex until lines.size)
                .firstOrNull { isSummaryLabelLine(lines[it]) }
                ?: lines.size
        } else {
            val merchantIndex = if (merchantLine != null) {
                lines.indexOfFirst { it === merchantLine }
            } else {
                -1
            }
            val afterMerchant = merchantIndex + 1
            endIndex = (afterMerchant until lines.size)
                .firstOrNull { isSummaryLabelLine(lines[it]) }
                ?: lines.size
            val firstAmountIndex = (afterMerchant until endIndex)
                .firstOrNull {
                    !isExcludedItemLine(lines[it]) &&
                        !isNonItemMetadataLine(lines[it]) &&
                        parseSectionAmountLine(lines[it], currencyCode, fractionDigits) != null
                }
                ?: endIndex
            val lastHeaderDateIndex = (afterMerchant until firstAmountIndex)
                .lastOrNull { hasDateOrTimeHeader(lines[it]) }
            startIndex = if (lastHeaderDateIndex != null) {
                lastHeaderDateIndex + 1
            } else {
                afterMerchant
            }
        }

        if (startIndex >= endIndex) return emptyList()

        val items = mutableListOf<ReceiptLineItem>()
        val pendingNameFragments = mutableListOf<String>()
        var currentDraft: DraftSectionItem? = null

        for (index in startIndex until endIndex) {
            val line = lines[index]
            if (isExcludedItemLine(line) || isNonItemMetadataLine(line)) continue

            val parsedAmountLine = parseSectionAmountLine(line, currencyCode, fractionDigits)
            if (parsedAmountLine != null) {
                if (currentDraft != null) {
                    finalizeDraftItem(currentDraft)?.let { items.add(it) }
                    if (items.size >= MAX_ITEMS) {
                        currentDraft = null
                        break
                    }
                }
                val fragments = mutableListOf<String>()
                fragments.addAll(pendingNameFragments)
                pendingNameFragments.clear()
                if (parsedAmountLine.namePart.isNotEmpty()) {
                    fragments.add(parsedAmountLine.namePart)
                }
                currentDraft = DraftSectionItem(
                    fragments = fragments,
                    quantity = parsedAmountLine.quantity,
                    amountMinor = parsedAmountLine.amountMinor,
                    hadEmptyNameOnAmountLine = parsedAmountLine.namePart.isEmpty(),
                )
            } else if (currentDraft != null) {
                currentDraft.fragments.add(line.text)
            } else {
                pendingNameFragments.add(line.text)
            }
        }

        if (currentDraft != null && items.size < MAX_ITEMS) {
            finalizeDraftItem(currentDraft)?.let { items.add(it) }
        }
        return items
    }

    private fun finalizeDraftItem(draft: DraftSectionItem): ReceiptLineItem? {
        val rawJoined = draft.fragments
            .joinToString(separator = " ")
            .trim()
            .replace(WHITESPACE_REGEX, " ")
        if (rawJoined.isEmpty()) return null

        val name: String
        val quantity: Int?
        if (draft.quantity == null && draft.hadEmptyNameOnAmountLine) {
            val (extractedName, extractedQty) = extractNameAndQuantity(rawJoined)
            name = extractedName
            quantity = extractedQty
        } else {
            name = rawJoined
            quantity = draft.quantity
        }
        if (!isValidItemName(name)) return null

        return ReceiptLineItem(
            name = name,
            quantity = quantity,
            amountMinor = draft.amountMinor,
        )
    }

    private fun parseSectionAmountLine(
        line: ReceiptLine,
        currencyCode: String,
        fractionDigits: Int,
    ): ParsedSectionAmountLine? {
        if (DATE_REGEX.containsMatchIn(line.text) || TIME_REGEX.containsMatchIn(line.text)) {
            return null
        }

        val lastMatch = findTrailingAmountMatch(line.text, currencyCode, fractionDigits) ?: return null
        var remaining = line.text
            .substring(0, lastMatch.range.first)
            .trim()
            .replace(TRAILING_CURRENCY_REGEX, "")
            .trim()
            .trimEnd('-', ':', ',', ' ')

        remaining = stripOptionalTrailingPriceToken(
            prefix = remaining,
            amountMinor = lastMatch.amountMinor,
            currencyCode = currencyCode,
            fractionDigits = fractionDigits,
        )

        val (namePart, quantity) = extractSectionNameAndQuantity(remaining)
        return ParsedSectionAmountLine(
            namePart = namePart,
            quantity = quantity,
            amountMinor = lastMatch.amountMinor,
        )
    }

    private fun stripOptionalTrailingPriceToken(
        prefix: String,
        amountMinor: Long,
        currencyCode: String,
        fractionDigits: Int,
    ): String {
        if (prefix.isEmpty()) return prefix
        val priceMatch = PRICE_AT_END_REGEX.find(prefix) ?: return prefix
        val priceToken = priceMatch.groupValues[2].trimEnd(',')
        val priceMinor = MoneyParser.parseToMinorUnits(priceToken, currencyCode)
            ?.takeIf { it > 0L }
            ?: return prefix

        val beforePrice = prefix
            .substring(0, priceMatch.range.first)
            .trim()
            .trimEnd('-', ':', ',', ' ')

        val isPriceToken = if (priceToken.contains('.')) {
            true
        } else {
            hasQuantityIndicator(beforePrice) ||
                (fractionDigits > 0 && priceMinor == amountMinor && beforePrice.isNotEmpty())
        }

        return if (isPriceToken) beforePrice else prefix
    }

    private fun hasQuantityIndicator(text: String): Boolean {
        if (text.isEmpty()) return false
        if (TRAILING_QTY_REGEX.containsMatchIn(text)) return true
        if (TRAILING_QTY_SUFFIX_X_REGEX.containsMatchIn(text)) return true
        if (LEADING_QTY_REGEX.containsMatchIn(text)) return true
        val lastToken = text.split(WHITESPACE_REGEX).lastOrNull() ?: return false
        return SHORT_DIGITS_REGEX.matches(lastToken)
    }

    private fun extractSectionNameAndQuantity(namePart: String): Pair<String, Int?> {
        if (namePart.isEmpty()) return "" to null
        if (SHORT_DIGITS_REGEX.matches(namePart)) {
            return "" to namePart.toIntOrNull()?.takeIf { it in 1..999 }
        }
        val suffixXMatch = TRAILING_QTY_SUFFIX_X_REGEX.find(namePart)
        if (suffixXMatch != null) {
            val rawQty = suffixXMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 }
            val strippedName = namePart.substring(0, suffixXMatch.range.first)
                .trim()
                .trimEnd('-', ':', ',', ' ')
            return strippedName to rawQty
        }
        return extractNameAndQuantity(namePart)
    }

    private fun findTrailingAmountMatch(
        text: String,
        currencyCode: String,
        fractionDigits: Int,
    ): MoneyMatch? {
        val parsedMatches = MONEY_CANDIDATE_REGEX
            .findAll(text)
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
        val lastMatch = parsedMatches.lastOrNull() ?: return null
        if (fractionDigits > 0 && !lastMatch.token.contains('.')) return null
        val suffix = text.substring(lastMatch.range.last + 1)
        if (suffix.any { it.isDigit() || it == '.' }) return null
        return lastMatch
    }

    private fun hasDateOrTimeHeader(line: ReceiptLine): Boolean =
        DATE_REGEX.containsMatchIn(line.text) ||
            TIME_REGEX.containsMatchIn(line.text) ||
            parseDateInLine(line.text) != null

    private fun isNonItemMetadataLine(line: ReceiptLine): Boolean {
        if (isHeaderOnlyLabel(line)) return true
        if (line.text.none { it.isLetterOrDigit() }) return true
        if (NON_ITEM_METADATA_TOKENS.any { line.upper.contains(it) }) return true
        if (TRANSACTION_ID_LABELS.any { line.upper.contains(it) }) return true
        if (RECEIPT_NUMBER_LABELS.any { line.upper.contains(it) }) return true
        if (hasDateOrTimeHeader(line)) return true
        if (line.upper.contains("PAID BY") ||
            line.upper.contains("PAID VIA") ||
            line.upper.contains("PAID ONLINE") ||
            line.upper.contains("PAYMENT")
        ) {
            return true
        }
        return false
    }

    private fun isExcludedItemLine(line: ReceiptLine): Boolean {
        if (ITEM_EXCLUDED_SUBSTRINGS.any { token -> line.totalLabelUpper.contains(token) }) return true
        if (TAX_WORD_REGEX.containsMatchIn(line.upper)) return true
        if (TIP_WORD_REGEX.containsMatchIn(line.upper)) return true
        if (isRoundOffLabel(line.upper)) return true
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

    private fun extractCandidateMatches(
        line: String,
        currencyCode: String,
        decimalOnly: Boolean,
    ): List<MoneyMatch> =
        MONEY_CANDIDATE_REGEX
            .findAll(line)
            .mapNotNull { match ->
                val after = line.substring(match.range.last + 1).trimStart()
                if (after.startsWith('%')) return@mapNotNull null
                if (match.range.first > 0 && line[match.range.first - 1] == '@') {
                    return@mapNotNull null
                }
                val cleaned = match.value.trimEnd(',')
                if (decimalOnly && !cleaned.contains('.')) return@mapNotNull null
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

    private class ReceiptLine(
        val text: String,
        val upper: String,
        val totalLabelUpper: String,
        val height: Int,
    )

    private data class MoneyMatch(
        val range: IntRange,
        val token: String,
        val amountMinor: Long,
    )

    private data class MatchedAmount(
        val lineText: String,
        val match: MoneyMatch,
    )

    private data class ParsedSectionAmountLine(
        val namePart: String,
        val quantity: Int?,
        val amountMinor: Long,
    )

    private class DraftSectionItem(
        val fragments: MutableList<String>,
        val quantity: Int?,
        val amountMinor: Long,
        val hadEmptyNameOnAmountLine: Boolean,
    )
}
