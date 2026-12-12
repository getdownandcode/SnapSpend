package com.getdownandcode.snapspend.domain.receipt

import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.model.ReceiptTaxLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptValidatorTest {

    private fun details(
        items: List<ReceiptLineItem> = listOf(
            ReceiptLineItem(description = "Coffee", quantityMilli = 1000L, unitPriceMinor = 10000L, lineTotalMinor = 10000L),
        ),
        subtotalAmountMinor: Long? = 10000L,
        discountAmountMinor: Long? = null,
        serviceChargeAmountMinor: Long? = null,
        taxAmountMinor: Long? = null,
        tipAmountMinor: Long? = null,
        roundOffMinor: Long? = null,
        totalAmountMinor: Long? = 10000L,
        taxLines: List<ReceiptTaxLine> = emptyList(),
    ): ReceiptDetails = ReceiptDetails(
        merchant = "Cafe",
        totalAmountMinor = totalAmountMinor,
        subtotalAmountMinor = subtotalAmountMinor,
        discountAmountMinor = discountAmountMinor,
        serviceChargeAmountMinor = serviceChargeAmountMinor,
        taxAmountMinor = taxAmountMinor,
        tipAmountMinor = tipAmountMinor,
        roundOffMinor = roundOffMinor,
        occurredAt = null,
        currencyCode = "INR",
        items = items,
        taxLines = taxLines,
        rawOcrText = "Cafe",
    )

    @Test
    fun `matching receipt has no issues`() {
        val issues = ReceiptValidator.validate(
            details(
                items = listOf(
                    ReceiptLineItem(description = "Sandwich", quantityMilli = 2000L, unitPriceMinor = 800L, lineTotalMinor = 1600L),
                    ReceiptLineItem(description = "Tea", quantityMilli = 1000L, unitPriceMinor = 1000L, lineTotalMinor = 1000L),
                ),
                subtotalAmountMinor = 2600L,
                taxAmountMinor = 130L,
                tipAmountMinor = 200L,
                totalAmountMinor = 2930L,
            ),
        )
        assertTrue(issues.isEmpty())
    }

    @Test
    fun `items sum mismatch against subtotal is reported`() {
        val issues = ReceiptValidator.validate(details(subtotalAmountMinor = 9000L, totalAmountMinor = 9000L))
        assertEquals(1, issues.size)
        assertEquals(ReceiptValidationCode.ITEMS_SUM_MISMATCH, issues.single().code)
        assertEquals(9000L, issues.single().expectedMinor)
        assertEquals(10000L, issues.single().actualMinor)
    }

    @Test
    fun `total equation mismatch is reported`() {
        val issues = ReceiptValidator.validate(details(taxAmountMinor = 500L, totalAmountMinor = 10000L))
        assertTrue(issues.any { it.code == ReceiptValidationCode.TOTAL_MISMATCH && it.expectedMinor == 10500L && it.actualMinor == 10000L })
    }

    @Test
    fun `per item quantity times unit price mismatch is reported`() {
        val issues = ReceiptValidator.validate(
            details(
                items = listOf(
                    ReceiptLineItem(description = "Coffee", quantityMilli = 2000L, unitPriceMinor = 10000L, lineTotalMinor = 15000L),
                ),
                subtotalAmountMinor = 15000L,
                totalAmountMinor = 15000L,
            ),
        )
        assertEquals(1, issues.size)
        assertEquals(ReceiptValidationCode.ITEM_LINE_MISMATCH, issues.single().code)
        assertEquals(0, issues.single().itemIndex)
        assertEquals(20000L, issues.single().expectedMinor)
        assertEquals(15000L, issues.single().actualMinor)
    }

    @Test
    fun `per item line with discount gross matches quantity times price`() {
        val issues = ReceiptValidator.validate(
            details(
                items = listOf(
                    ReceiptLineItem(
                        description = "Coffee",
                        quantityMilli = 2000L,
                        unitPriceMinor = 10000L,
                        lineTotalMinor = 18000L,
                        discountMinor = 2000L,
                    ),
                ),
                subtotalAmountMinor = 18000L,
                totalAmountMinor = 18000L,
            ),
        )
        assertTrue(issues.none { it.code == ReceiptValidationCode.ITEM_LINE_MISMATCH })
    }

    @Test
    fun `missing optional fields produce no issues`() {
        val issues = ReceiptValidator.validate(
            details(items = emptyList(), subtotalAmountMinor = null, totalAmountMinor = null),
        )
        assertTrue(issues.isEmpty())
    }

    @Test
    fun `tax lines sum is used when tax amount is absent`() {
        val issues = ReceiptValidator.validate(
            details(
                taxLines = listOf(ReceiptTaxLine(name = "CGST", rateBasisPoints = 250, amountMinor = 250L)),
                totalAmountMinor = 10250L,
            ),
        )
        assertTrue(issues.none { it.code == ReceiptValidationCode.TOTAL_MISMATCH })
    }
}
