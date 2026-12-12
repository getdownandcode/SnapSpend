package com.getdownandcode.snapspend.domain.export

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.model.ReceiptTaxLine
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptCsvExporterTest {

    @Test
    fun `csv is one flat table with header and one row per item and plain numbers`() {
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
        val lines = csv.lines()

        assertEquals(2, lines.size)
        val header = lines[0].split(",")
        assertEquals("date", header.first())
        assertEquals("merchant", header[1])
        assertEquals("grand_total", header[13])
        assertEquals("item_description", header[23])
        assertEquals("note", header.last())

        val row = parseCsvLine(lines[1])
        assertEquals(30, row.size)
        assertEquals("2026-12-10T06:52:00Z", row[0])
        assertEquals("Donebiryani Mane", row[1])
        assertEquals("12 MG Road", row[2])
        assertEquals("29AABCB1234E1Z2", row[4])
        assertEquals("215.00", row[5])
        assertEquals("INR", row[6])
        assertEquals("300.00", row[7])
        assertEquals("-95.00", row[8])
        assertEquals("5.00", row[9])
        assertEquals("10.26", row[10])
        assertEquals("-0.26", row[12])
        assertEquals("215.00", row[13])
        assertEquals("Online", row[14])
        assertEquals("1234", row[15])
        assertEquals("220.00", row[16])
        assertEquals("23412", row[19])
        assertEquals("Butter Chicken, Large", row[23])
        assertEquals("1.5", row[24])
        assertEquals("200.00", row[25])
        assertEquals("300.00", row[26])
        assertEquals("10.00", row[27])
        assertEquals("CGST 2.5% = 5.13; SGST 2.5% = 5.13", row[28])
        assertEquals("Lunch", row[29])
        // Raw OCR text is kept out of the tidy CSV.
        assertTrue(!csv.contains("Grand Total 215.00\n"))
    }

    @Test
    fun `csv without items is a single data row and numbers have no grouping`() {
        val expense = Expense(
            id = 1L,
            amountMinor = 123450L,
            currencyCode = "INR",
            merchant = "Metro Station",
            note = null,
            occurredAt = Instant.parse("2026-12-08T09:00:00Z"),
        )

        val lines = ReceiptCsvExporter.toCsv(expense).lines()

        assertEquals(2, lines.size)
        val row = parseCsvLine(lines[1])
        assertEquals("Metro Station", row[1])
        assertEquals("1234.50", row[5])
        assertEquals("", row[23])
        assertEquals("", row[29])
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    current.append(ch)
                }
            } else if (ch == '"') {
                inQuotes = true
            } else if (ch == ',') {
                result.add(current.toString())
                current.clear()
            } else {
                current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
