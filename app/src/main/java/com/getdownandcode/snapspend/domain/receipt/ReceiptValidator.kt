package com.getdownandcode.snapspend.domain.receipt

import com.getdownandcode.snapspend.domain.model.ReceiptDetails

enum class ReceiptValidationCode {
    ITEMS_SUM_MISMATCH,
    TOTAL_MISMATCH,
    ITEM_LINE_MISMATCH,
}

data class ReceiptValidationIssue(
    val code: ReceiptValidationCode,
    val expectedMinor: Long,
    val actualMinor: Long,
    val itemIndex: Int? = null,
)

object ReceiptValidator {

    fun validate(details: ReceiptDetails): List<ReceiptValidationIssue> {
        val issues = mutableListOf<ReceiptValidationIssue>()

        val itemsSum = details.items.sumOf { it.lineTotalMinor }
        val subtotal = details.subtotalAmountMinor
        if (details.items.isNotEmpty() && subtotal != null && kotlin.math.abs(itemsSum - subtotal) > 2L) {
            issues.add(
                ReceiptValidationIssue(
                    code = ReceiptValidationCode.ITEMS_SUM_MISMATCH,
                    expectedMinor = subtotal,
                    actualMinor = itemsSum,
                ),
            )
        }

        details.items.forEachIndexed { index, item ->
            val quantityMilli = item.quantityMilli
            val unitPriceMinor = item.unitPriceMinor
            if (quantityMilli != null && unitPriceMinor != null) {
                val expectedGross = (unitPriceMinor * quantityMilli + 500L) / 1000L
                val actualGross = item.lineTotalMinor + (item.discountMinor ?: 0L)
                if (kotlin.math.abs(expectedGross - actualGross) > 1L) {
                    issues.add(
                        ReceiptValidationIssue(
                            code = ReceiptValidationCode.ITEM_LINE_MISMATCH,
                            expectedMinor = expectedGross,
                            actualMinor = actualGross,
                            itemIndex = index,
                        ),
                    )
                }
            }
        }

        val base = subtotal ?: itemsSum.takeIf { details.items.isNotEmpty() }
        val total = details.totalAmountMinor
        val hasAdjustments = details.serviceChargeAmountMinor != null ||
            details.taxAmountMinor != null ||
            details.taxLines.isNotEmpty() ||
            details.tipAmountMinor != null ||
            details.discountAmountMinor != null ||
            details.roundOffMinor != null
        if (base != null && total != null && hasAdjustments) {
            val tax = details.taxAmountMinor ?: details.taxLines.sumOf { it.amountMinor }
            val expectedTotal = base +
                (details.serviceChargeAmountMinor ?: 0L) +
                tax +
                (details.discountAmountMinor ?: 0L) +
                (details.tipAmountMinor ?: 0L) +
                (details.roundOffMinor ?: 0L)
            if (kotlin.math.abs(expectedTotal - total) > 2L) {
                issues.add(
                    ReceiptValidationIssue(
                        code = ReceiptValidationCode.TOTAL_MISMATCH,
                        expectedMinor = expectedTotal,
                        actualMinor = total,
                    ),
                )
            }
        }

        return issues
    }
}
