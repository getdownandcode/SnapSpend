package com.getdownandcode.snapspend.domain.export

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.model.ReceiptTaxLine
import java.time.Instant
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptCsvExporterTest {

    @Test
    fun `csv contains scalar fields item rows tax lines and scanned text`() {
        val expense = Expense(
            id = 7L,
            amountMinor = 21500L,
            currencyCode = "INR",
            merchant = "Donebiryani Mane",
            note = "Lunch",
            occurredAt = Instant.parse("2026-12-10T06:52:00Z"),
            receipt = ReceiptDetails(
                merchant = "Donebiryani Mane",
                merchantAddress = "12 MG Road",
                merchantPhone = "9876543210",
                merchantTaxId = "29AABCB1234E1Z2",
                totalAmountMinor = 21500L,
                subtotalAmountMinor = 30000L,
                discountAmountMinor = -9500L,
                serviceChargeAmountMinor = 500L,
                taxAmountMinor = 1026L,
                roundOffMinor = -26L,
                transactionId = "TXN-1",
                orderNumber = "23412",
                paymentMethod = "Online",
                cardLast4 = "1234",
                amountTenderedMinor = 22000L,
                changeGivenMinor = 500L,
                occurredAt = Instant.parse("2026-12-10T06:52:00Z"),
                currencyCode = "INR",
                items = listOf(
                    ReceiptLineItem(
                        description = "Butter Chicken, Large",
                        quantityMilli = 1500L,
                        unitPriceMinor = 20000L,
                        lineTotalMinor = 30000L,
                        discountMinor = 1000L,
                    ),
                ),
                taxLines = listOf(
                    ReceiptTaxLine(name = "CGST", rateBasisPoints = 250, amountMinor = 513L),
                    ReceiptTaxLine(name = "SGST", rateBasisPoints = 250, amountMinor = 513L),
                ),
                rawOcrText = "Donebiryani Mane\nGrand Total 215.00",
            ),
        )

        val csv = ReceiptCsvExporter.toCsv(expense)

        assertTrue(csv.contains("Donebiryani Mane"))
        assertTrue(csv.contains("Merchant address"))
        assertTrue(csv.contains("12 MG Road"))
        assertTrue(csv.contains("29AABCB1234E1Z2"))
        assertTrue(csv.contains("Order number"))
        assertTrue(csv.contains("23412"))
        assertTrue(csv.contains("Service charge"))
        assertTrue(csv.contains("Card last 4"))
        assertTrue(csv.contains("1234"))
        assertTrue(csv.contains("Description,Quantity,Unit price,Line total,Discount"))
        // Comma in the description must be quoted.
        assertTrue(csv.contains("\"Butter Chicken, Large\",1.5"))
        assertTrue(csv.contains("Tax breakdown"))
        assertTrue(csv.contains("CGST,2.5"))
        assertTrue(csv.contains("SGST,2.5"))
        assertTrue(csv.contains("Scanned text"))
        assertTrue(csv.contains("Grand Total 215.00"))
    }

    @Test
    fun `csv for manual expense has no items section`() {
        val expense = Expense(
            id = 1L,
            amountMinor = 45000L,
            currencyCode = "INR",
            merchant = "Metro Station",
            note = "Monthly pass",
            occurredAt = Instant.parse("2026-12-08T09:00:00Z"),
        )

        val csv = ReceiptCsvExporter.toCsv(expense)

        assertTrue(csv.contains("Metro Station"))
        assertTrue(csv.contains("Monthly pass"))
        assertTrue(!csv.contains("Description,Quantity"))
    }
}
