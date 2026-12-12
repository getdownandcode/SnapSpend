package com.getdownandcode.snapspend.domain.receipt

import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.model.ReceiptTaxLine
import com.getdownandcode.snapspend.domain.model.parseQuantityMilli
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
    private val GSTIN_REGEX = Regex("[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]")
    private val PERCENT_REGEX = Regex("(\\d+(?:\\.\\d+)?)\\s*%")
    private val CARD_LAST4_MASKED_REGEX = Regex("(?:\\*{2,}|X{2,})\\s*(\\d{4})(?!\\d)", RegexOption.IGNORE_CASE)
    private val CARD_LAST4_AT_END_REGEX = Regex("(?<![0-9])(\\d{4})\\s*$")
    private val DECIMAL_QTY_REGEX = Regex("^\\d{1,3}\\.\\d{1,3}$")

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
    private val NUMERIC_DMY_DATE_REGEX = Regex("\\b(\\d{1,2})[-/,](\\d{1,2})[-/,](\\d{2}|\\d{4})\\b")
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

    private val ORDER_NUMBER_LABELS = listOf(
        "ORDER NUMBER",
        "ORDER ID",
        "ORDER NO",
        "ORDER#",
    )

    private val TABLE_NUMBER_LABELS = listOf(
        "TABLE NO",
        "TABLE NUMBER",
        "TABLE#",
        "TABLE",
    )

    private val SERVICE_CHARGE_LABELS = listOf(
        "SERVICE CHARGE",
        "SERVICE",
    )

    private val RECEIPT_NUMBER_LABELS = listOf(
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
        return parseOcrLines(lines = wrappedLines, currencyCode = currencyCode).copy(rawOcrText = rawText)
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
        val merchantIndex = merchantLine?.let { logicalLines.indexOfFirst { it === merchantLine } } ?: -1

        val subtotalAmountMinor = detectSubtotalAmountMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val taxLines = detectTaxLines(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val totalTaxOverride = detectTotalTaxOverrideAmountMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val taxAmountMinor = totalTaxOverride
            ?: taxLines.sumOf { it.amountMinor }.takeIf { it > 0L }
            ?: detectTaxAmountMinor(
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
        val merchantAddress = detectMerchantAddress(logicalLines, merchantIndex)
        val merchantPhone = detectMerchantPhone(logicalLines)
        val merchantTaxId = detectMerchantTaxId(logicalLines)
        val orderNumber = extractIdentifier(logicalLines, ORDER_NUMBER_LABELS)
        val tableNumber = extractIdentifier(logicalLines, TABLE_NUMBER_LABELS)
        val cashier = extractCashier(logicalLines)
        val serviceChargeAmountMinor = detectServiceChargeAmountMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val cardLast4 = detectCardLast4(logicalLines)
        val amountTenderedMinor = detectAmountTenderedMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )
        val changeGivenMinor = detectChangeGivenMinor(
            lines = logicalLines,
            currencyCode = effectiveCurrency,
            fractionDigits = effectiveFractionDigits,
        )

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
            serviceChargeAmountMinor = serviceChargeAmountMinor,
            tipAmountMinor = tipAmountMinor,
            discountAmountMinor = discountAmountMinor,
            roundOffMinor = roundOffMinor,
        )

        val confidence = mutableMapOf<String, Float>()
        if (merchant != null) {
            confidence["merchant"] = if ((merchantLine?.height ?: 0) > 0) 0.8f else 0.65f
        }
        if (totalAmountMinor != null) {
            confidence["total"] = when {
                labelledTotal != null && totalAmountMinor != labelledTotal -> 0.75f
                labelledTotal != null && hasExactTotalLabelSameLine(
                    logicalLines,
                    effectiveCurrency,
                ) -> 0.9f
                labelledTotal != null && hasTotalLabelLine(logicalLines) -> 0.7f
                else -> 0.5f
            }
        }
        if (subtotalAmountMinor != null) {
            confidence["subtotal"] = if (hasSameLineLabelCandidate(logicalLines, effectiveCurrency) { line ->
                    SUBTOTAL_LABELS.any { line.totalLabelUpper.contains(it) }
                }
            ) {
                0.9f
            } else {
                0.7f
            }
        }
        if (taxAmountMinor != null) {
            confidence["tax"] = when {
                totalTaxOverride != null -> 0.9f
                taxLines.isNotEmpty() -> 0.85f
                else -> 0.7f
            }
        }
        if (discountAmountMinor != null) {
            confidence["discount"] = if (hasSameLineLabelCandidate(logicalLines, effectiveCurrency) { line ->
                    line.upper.contains("DISCOUNT")
                }
            ) {
                0.9f
            } else {
                0.7f
            }
        }
        if (serviceChargeAmountMinor != null) {
            confidence["serviceCharge"] = if (hasSameLineLabelCandidate(logicalLines, effectiveCurrency) { line ->
                    SERVICE_CHARGE_LABELS.any { line.upper.contains(it) }
                }
            ) {
                0.9f
            } else {
                0.7f
            }
        }
        if (tipAmountMinor != null) {
            confidence["tip"] = if (hasSameLineLabelCandidate(logicalLines, effectiveCurrency) { line ->
                    TIP_WORD_REGEX.containsMatchIn(line.upper) || line.upper.contains("GRATUITY")
                }
            ) {
                0.9f
            } else {
                0.7f
            }
        }
        if (roundOffMinor != null) {
            confidence["roundOff"] = if (hasSameLineLabelCandidate(logicalLines, effectiveCurrency) { line ->
                    isRoundOffLabel(line.upper)
                }
            ) {
                0.9f
            } else {
                0.7f
            }
        }
        if (occurredAt != null) {
            confidence["date"] = if (logicalLines.any { line ->
                    ISO_DATE_REGEX.containsMatchIn(line.text) ||
                        MONTH_NAME_DATE_REGEX.containsMatchIn(line.text)
                }
            ) {
                0.9f
            } else {
                0.85f
            }
        }
        if (transactionId != null) confidence["transactionId"] = 0.9f
        if (receiptNumber != null) confidence["receiptNumber"] = 0.9f
        if (orderNumber != null) confidence["orderNumber"] = 0.9f
        if (paymentMethod != null) {
            confidence["paymentMethod"] = when (paymentMethod) {
                "Cash" -> 0.6f
                "Card" -> 0.7f
                else -> 0.85f
            }
        }

        return ReceiptDetails(
            merchant = merchant,
            merchantAddress = merchantAddress,
            merchantPhone = merchantPhone,
            merchantTaxId = merchantTaxId,
            totalAmountMinor = totalAmountMinor,
            subtotalAmountMinor = subtotalAmountMinor,
            discountAmountMinor = discountAmountMinor,
            serviceChargeAmountMinor = serviceChargeAmountMinor,
            taxAmountMinor = taxAmountMinor,
            tipAmountMinor = tipAmountMinor,
            roundOffMinor = roundOffMinor,
            transactionId = transactionId,
            orderNumber = orderNumber,
            receiptNumber = receiptNumber,
            tableNumber = tableNumber,
            cashier = cashier,
            paymentMethod = paymentMethod,
            cardLast4 = cardLast4,
            amountTenderedMinor = amountTenderedMinor,
            changeGivenMinor = changeGivenMinor,
            occurredAt = occurredAt,
            currencyCode = effectiveCurrency,
            items = items,
            taxLines = taxLines,
            rawOcrText = rawText,
            confidence = confidence,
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

    private fun isSectionEndLine(line: ReceiptLine): Boolean =
        isSummaryLabelLine(line) && !line.upper.contains("DISCOUNT")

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
        serviceChargeAmountMinor: Long?,
        tipAmountMinor: Long?,
        discountAmountMinor: Long?,
        roundOffMinor: Long?,
    ): Long? {
        val hasBase = subtotalAmountMinor != null || items.isNotEmpty()
        val hasAdjustment = discountAmountMinor != null || roundOffMinor != null
        if (!hasBase || !hasAdjustment) return labelledTotal

        val base = subtotalAmountMinor ?: items.sumOf { it.lineTotalMinor }
        val computed = base +
            (taxAmountMinor ?: 0L) +
            (serviceChargeAmountMinor ?: 0L) +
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

    private fun hasSameLineLabelCandidate(
        lines: List<ReceiptLine>,
        currencyCode: String,
        predicate: (ReceiptLine) -> Boolean,
    ): Boolean = lines.any { line ->
        predicate(line) &&
            extractCandidateMatches(line.text, currencyCode, decimalOnly = false).isNotEmpty()
    }

    private fun hasExactTotalLabelSameLine(
        lines: List<ReceiptLine>,
        currencyCode: String,
    ): Boolean = lines.any { line ->
        !line.upper.contains("TOTAI") &&
            !line.upper.contains("T0TAL") &&
            TOTAL_LABELS.any { label -> line.totalLabelUpper.contains(label) } &&
            extractCandidateMatches(line.text, currencyCode, decimalOnly = false).isNotEmpty()
    }

    private fun hasTotalLabelLine(lines: List<ReceiptLine>): Boolean = lines.any { line ->
        TOTAL_LABELS.any { label -> line.totalLabelUpper.contains(label) } ||
            line.upper.contains("TOTAI") ||
            line.upper.contains("T0TAL")
    }

    private fun detectMerchantAddress(lines: List<ReceiptLine>, merchantIndex: Int): String? {
        if (merchantIndex < 0) return null
        val addressKeywords = listOf(
            "STREET", "ROAD", "RD.", "AVENUE", "LANE", "NAGAR", "CITY", "TOWN",
            "DISTRICT", "PIN", "SECTOR", "MARKET", "MARG", "CHOWK",
        )
        val pinRegex = Regex("\\b\\d{6}\\b")
        val parts = mutableListOf<String>()
        var index = merchantIndex + 1
        while (index < lines.size && parts.size < 2 && index < MERCHANT_HEADER_LINE_LIMIT) {
            val line = lines[index]
            val looksAddress = addressKeywords.any { line.upper.contains(it) } ||
                pinRegex.containsMatchIn(line.text)
            if (!looksAddress || isLabelLine(line) || hasDateOrTimeHeader(line)) break
            parts.add(line.text)
            index++
        }
        return parts.joinToString(separator = ", ").takeIf { it.isNotBlank() }
    }

    private fun detectMerchantPhone(lines: List<ReceiptLine>): String? {
        val header = lines.take(MERCHANT_HEADER_LINE_LIMIT)
        for (line in header) {
            val labelEnd = listOf("PHONE", "MOBILE", "TEL", "MOB").firstNotNullOfOrNull { label ->
                val labelIndex = line.upper.indexOf(label)
                if (labelIndex >= 0) labelIndex + label.length else null
            } ?: continue
            val after = line.text.substring(labelEnd.coerceAtMost(line.text.length))
                .trimStart(':', '-', ' ')
            cleanedPhone(after)?.let { return it }
        }
        for (line in header) {
            if (line.text.any { it.isLetter() }) continue
            cleanedPhone(line.text)?.let { return it }
        }
        return null
    }

    private fun cleanedPhone(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length !in 10..15) return null
        return if (hasPlus) "+$digits" else digits
    }

    private fun detectMerchantTaxId(lines: List<ReceiptLine>): String? {
        for (line in lines) {
            GSTIN_REGEX.find(line.upper)?.let { return it.value }
        }
        return extractIdentifier(lines, listOf("GSTIN", "TAX ID", "TIN", "VAT", "ABN"))
    }

    private fun extractCashier(lines: List<ReceiptLine>): String? {
        for (line in lines) {
            val labelIndex = line.upper.indexOf("CASHIER")
            if (labelIndex < 0) continue
            val after = line.text
                .substring((labelIndex + "CASHIER".length).coerceAtMost(line.text.length))
                .trimStart(':', '-', ' ')
            if (after.isEmpty()) continue
            val words = after.split(WHITESPACE_REGEX)
                .takeWhile { token -> token.isNotEmpty() && token.all { it.isLetter() || it == '.' } }
                .take(3)
            if (words.isNotEmpty()) return words.joinToString(separator = " ")
        }
        return null
    }

    private fun detectServiceChargeAmountMinor(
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
                SERVICE_CHARGE_LABELS.any { label -> line.upper.contains(label) }
        }?.match?.amountMinor

    private fun detectTotalTaxOverrideAmountMinor(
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
                line.totalLabelUpper.contains("TOTAL TAX")
        }?.match?.amountMinor

    private fun detectTaxLines(
        lines: List<ReceiptLine>,
        currencyCode: String,
        fractionDigits: Int,
    ): List<ReceiptTaxLine> {
        val result = mutableListOf<ReceiptTaxLine>()
        for ((index, line) in lines.withIndex()) {
            if (EXCLUDED_TOTAL_LINE_TOKENS.any { line.upper.contains(it) }) continue
            if (line.totalLabelUpper.contains("TOTAL TAX")) continue
            if (!isIndividualTaxLabel(line)) continue
            val amount = extractCandidateMatches(line.text, currencyCode, decimalOnly = false)
                .lastOrNull()
                ?: findLookaheadCandidate(lines, index, currencyCode, fractionDigits)?.match
                ?: continue
            val name = when {
                line.upper.contains("CGST") -> "CGST"
                line.upper.contains("SGST") -> "SGST"
                line.upper.contains("IGST") -> "IGST"
                line.upper.contains("VAT") -> "VAT"
                else -> "TAX"
            }
            val rateBasisPoints = PERCENT_REGEX.find(line.text)
                ?.let { parsePercentToBasisPoints(it.groupValues[1]) }
            result.add(
                ReceiptTaxLine(
                    name = name,
                    rateBasisPoints = rateBasisPoints,
                    amountMinor = amount.amountMinor,
                ),
            )
        }
        return result
    }

    private fun parsePercentToBasisPoints(raw: String): Int? {
        val parts = raw.split(".")
        if (parts.size > 2) return null
        val whole = parts[0].toIntOrNull() ?: return null
        val fraction = if (parts.size == 2) {
            parts[1].padEnd(2, '0').take(2)
        } else {
            "00"
        }
        val fractionValue = fraction.toIntOrNull() ?: return null
        return whole * 100 + fractionValue
    }

    private fun detectCardLast4(lines: List<ReceiptLine>): String? {
        for (line in lines) {
            CARD_LAST4_MASKED_REGEX.find(line.text)?.let { return it.groupValues[1] }
            if (line.upper.contains("CARD")) {
                CARD_LAST4_AT_END_REGEX.find(line.text.trim())?.let { return it.groupValues[1] }
            }
        }
        return null
    }

    private fun detectAmountTenderedMinor(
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
            listOf("AMOUNT TENDERED", "CASH TENDERED", "TENDERED", "RECEIVED")
                .any { line.upper.contains(it) }
        }?.match?.amountMinor

    private fun detectChangeGivenMinor(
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
            line.upper.contains("CHANGE")
        }?.match?.amountMinor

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

            val (nameWithoutPrice, unitPriceMinor) = stripOptionalTrailingPriceToken(
                prefix = rawNamePart,
                amountMinor = lastMatch.amountMinor,
                currencyCode = currencyCode,
                fractionDigits = fractionDigits,
            )
            val (name, quantityMilli) = extractNameAndQuantity(nameWithoutPrice)
            if (!isValidItemName(name)) continue

            items.add(
                ReceiptLineItem(
                    description = name,
                    quantityMilli = quantityMilli,
                    unitPriceMinor = unitPriceMinor,
                    lineTotalMinor = lastMatch.amountMinor,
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
                .firstOrNull { isSectionEndLine(lines[it]) }
                ?: lines.size
        } else {
            val merchantIndex = if (merchantLine != null) {
                lines.indexOfFirst { it === merchantLine }
            } else {
                -1
            }
            val afterMerchant = merchantIndex + 1
            endIndex = (afterMerchant until lines.size)
                .firstOrNull { isSectionEndLine(lines[it]) }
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
            if (line.upper.contains("DISCOUNT")) {
                val draft = currentDraft
                val candidate = extractCandidateMatches(
                    line.text,
                    currencyCode,
                    decimalOnly = false,
                ).lastOrNull()
                if (draft != null && candidate != null && draft.discountMinor == null) {
                    draft.discountMinor = candidate.amountMinor
                    finalizeDraftItem(draft)?.let { items.add(it) }
                    currentDraft = null
                    if (items.size >= MAX_ITEMS) break
                    continue
                }
            }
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
                    quantityMilli = parsedAmountLine.quantityMilli,
                    unitPriceMinor = parsedAmountLine.unitPriceMinor,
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
        val quantityMilli: Long?
        if (draft.quantityMilli == null && draft.hadEmptyNameOnAmountLine) {
            val (extractedName, extractedQty) = extractNameAndQuantity(rawJoined)
            name = extractedName
            quantityMilli = extractedQty
        } else {
            name = rawJoined
            quantityMilli = draft.quantityMilli
        }
        if (!isValidItemName(name)) return null

        return ReceiptLineItem(
            description = name,
            quantityMilli = quantityMilli,
            unitPriceMinor = draft.unitPriceMinor,
            lineTotalMinor = draft.amountMinor,
            discountMinor = draft.discountMinor,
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

        val (remainingWithoutPrice, unitPriceMinor) = stripOptionalTrailingPriceToken(
            prefix = remaining,
            amountMinor = lastMatch.amountMinor,
            currencyCode = currencyCode,
            fractionDigits = fractionDigits,
        )

        val (namePart, quantityMilli) = extractSectionNameAndQuantity(remainingWithoutPrice)
        return ParsedSectionAmountLine(
            namePart = namePart,
            quantityMilli = quantityMilli,
            unitPriceMinor = unitPriceMinor,
            amountMinor = lastMatch.amountMinor,
        )
    }

    private fun stripOptionalTrailingPriceToken(
        prefix: String,
        amountMinor: Long,
        currencyCode: String,
        fractionDigits: Int,
    ): Pair<String, Long?> {
        if (prefix.isEmpty()) return prefix to null
        val priceMatch = PRICE_AT_END_REGEX.find(prefix) ?: return prefix to null
        val priceToken = priceMatch.groupValues[2].trimEnd(',')
        val priceMinor = MoneyParser.parseToMinorUnits(priceToken, currencyCode)
            ?.takeIf { it > 0L }
            ?: return prefix to null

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

        return if (isPriceToken) beforePrice to priceMinor else prefix to null
    }

    private fun hasQuantityIndicator(text: String): Boolean {
        if (text.isEmpty()) return false
        if (TRAILING_QTY_REGEX.containsMatchIn(text)) return true
        if (TRAILING_QTY_SUFFIX_X_REGEX.containsMatchIn(text)) return true
        if (LEADING_QTY_REGEX.containsMatchIn(text)) return true
        val lastToken = text.split(WHITESPACE_REGEX).lastOrNull() ?: return false
        return SHORT_DIGITS_REGEX.matches(lastToken)
    }

    private fun extractSectionNameAndQuantity(namePart: String): Pair<String, Long?> {
        if (namePart.isEmpty()) return "" to null
        if (SHORT_DIGITS_REGEX.matches(namePart)) {
            val qtyMilli = namePart.toLongOrNull()
                ?.takeIf { it in 1L..999L }?.let { it * 1000L }
            return "" to qtyMilli
        }
        val suffixXMatch = TRAILING_QTY_SUFFIX_X_REGEX.find(namePart)
        if (suffixXMatch != null) {
            val rawQtyMilli = suffixXMatch.groupValues[1].toLongOrNull()
                ?.takeIf { it in 1L..999L }?.let { it * 1000L }
            val strippedName = namePart.substring(0, suffixXMatch.range.first)
                .trim()
                .trimEnd('-', ':', ',', ' ')
            return strippedName to rawQtyMilli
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
        if (ORDER_NUMBER_LABELS.any { line.upper.contains(it) }) return true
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

    private fun extractNameAndQuantity(namePart: String): Pair<String, Long?> {
        val trailingMatch = TRAILING_QTY_REGEX.find(namePart)
        if (trailingMatch != null) {
            val rawQtyMilli = trailingMatch.groupValues[1].toLongOrNull()
                ?.takeIf { it in 1L..999L }?.let { it * 1000L }
            val strippedName = namePart.substring(0, trailingMatch.range.first)
                .trim()
                .trimEnd('-', ':', ',', ' ')
            return strippedName to rawQtyMilli
        }

        val leadingMatch = LEADING_QTY_REGEX.find(namePart)
        if (leadingMatch != null) {
            val rawQtyMilli = leadingMatch.groupValues[1].toLongOrNull()
                ?.takeIf { it in 1L..999L }?.let { it * 1000L }
            val strippedName = namePart.substring(leadingMatch.range.last + 1)
                .trim()
                .trimEnd('-', ':', ',', ' ')
            return strippedName to rawQtyMilli
        }

        val tokens = namePart.split(WHITESPACE_REGEX)
        if (tokens.size >= 2) {
            val lastToken = tokens.last()
            val qtyMilli = when {
                SHORT_DIGITS_REGEX.matches(lastToken) ->
                    lastToken.toLongOrNull()?.takeIf { it in 1L..999L }?.let { it * 1000L }
                DECIMAL_QTY_REGEX.matches(lastToken) -> parseQuantityMilli(lastToken)
                else -> null
            }
            if (qtyMilli != null) {
                val strippedName = tokens.dropLast(1)
                    .joinToString(separator = " ")
                    .trim()
                    .trimEnd('-', ':', ',', ' ')
                return strippedName to qtyMilli
            }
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
        for ((index, line) in lines.withIndex()) {
            val localDate = parseDateInLine(line.text) ?: continue
            val localTime = parseTimeInLine(line.text)
                ?: lines.getOrNull(index + 1)?.let { parseTimeInLine(it.text) }
                ?: lines.getOrNull(index - 1)?.let { parseTimeInLine(it.text) }
                ?: LocalTime.MIDNIGHT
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
        val quantityMilli: Long?,
        val unitPriceMinor: Long?,
        val amountMinor: Long,
    )

    private class DraftSectionItem(
        val fragments: MutableList<String>,
        val quantityMilli: Long?,
        val unitPriceMinor: Long?,
        val amountMinor: Long,
        val hadEmptyNameOnAmountLine: Boolean,
    ) {
        var discountMinor: Long? = null
    }
}
