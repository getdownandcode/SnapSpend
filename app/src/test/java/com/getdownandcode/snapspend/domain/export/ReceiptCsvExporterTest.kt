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
            category = "Food & Dining",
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
        assertEquals("category", header[2])
        assertEquals("grand_total", header[14])
        assertEquals("item_description", header[24])
        assertEquals("note", header.last())

        val row = parseCsvLine(lines[1])
        assertEquals(31, row.size)
        assertEquals("2026-12-10T06:52:00Z", row[0])
        assertEquals("Donebiryani Mane", row[1])
        assertEquals("Food & Dining", row[2])
        assertEquals("12 MG Road", row[3])
        assertEquals("29AABCB1234E1Z2", row[5])
        assertEquals("215.00", row[6])
        assertEquals("INR", row[7])
        assertEquals("300.00", row[8])
        assertEquals("-95.00", row[9])
        assertEquals("5.00", row[10])
        assertEquals("10.26", row[11])
        assertEquals("-0.26", row[13])
        assertEquals("215.00", row[14])
        assertEquals("Online", row[15])
        assertEquals("1234", row[16])
        assertEquals("220.00", row[17])
        assertEquals("23412", row[20])
        assertEquals("Butter Chicken, Large", row[24])
        assertEquals("1.5", row[25])
        assertEquals("200.00", row[26])
        assertEquals("300.00", row[27])
        assertEquals("10.00", row[28])
        assertEquals("CGST 2.5% = 5.13; SGST 2.5% = 5.13", row[29])
        assertEquals("Lunch", row[30])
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
        assertEquals("", row[2])
        assertEquals("1234.50", row[6])
        assertEquals("", row[24])
        assertEquals("", row[30])
    }

    @Test
    fun `bulk csv of empty list yields header row only`() {
        val csv = ReceiptCsvExporter.toCsv(emptyList())
        val lines = csv.lines()

        assertEquals(1, lines.size)
        assertEquals(
            "date,merchant,category,amount,currency,subtotal,discount,service_charge,tax,tip,round_off," +
                "grand_total,payment_method,card_last4,amount_tendered,change_given," +
                "transaction_id,order_number,receipt_number,table_number,cashier," +
                "items_count,items_summary,tax_breakdown,note",
            lines.single(),
        )
    }

    @Test
    fun `bulk csv writes one row per expense in order with items summary and blank manual receipt cols`() {
        val receiptExpense = Expense(
            id = 10L,
            amountMinor = 65500L,
            currencyCode = "INR",
            merchant = "Donebiryani Mane",
            note = "Team lunch, Friday",
            occurredAt = Instant.parse("2026-12-10T12:30:00Z"),
            category = "Food & Dining",
            receipt = ReceiptDetails(
                merchant = "Donebiryani Mane",
                totalAmountMinor = 65500L,
                subtotalAmountMinor = 60000L,
                discountAmountMinor = -2000L,
                serviceChargeAmountMinor = 1500L,
                taxAmountMinor = 3000L,
                tipAmountMinor = 3100L,
                roundOffMinor = -100L,
                transactionId = "TXN-10",
                orderNumber = "ORD-9",
                receiptNumber = "RCP-42",
                tableNumber = "T-5",
                cashier = "Asha",
                paymentMethod = "Card",
                cardLast4 = "4242",
                amountTenderedMinor = 66000L,
                changeGivenMinor = 500L,
                occurredAt = Instant.parse("2026-12-10T12:30:00Z"),
                currencyCode = "INR",
                items = listOf(
                    ReceiptLineItem(
                        description = "Butter Chicken, Large",
                        quantityMilli = 2000L,
                        unitPriceMinor = 15000L,
                        lineTotalMinor = 30000L,
                    ),
                    ReceiptLineItem(
                        description = "Garlic Naan",
                        quantityMilli = 3000L,
                        unitPriceMinor = null,
                        lineTotalMinor = 12000L,
                    ),
                    ReceiptLineItem(
                        description = "Lassi",
                        quantityMilli = null,
                        unitPriceMinor = 4000L,
                        lineTotalMinor = 4000L,
                    ),
                    ReceiptLineItem(
                        description = "Croissant",
                        quantityMilli = null,
                        unitPriceMinor = null,
                        lineTotalMinor = 14000L,
                    ),
                ),
                taxLines = listOf(
                    ReceiptTaxLine(name = "CGST", rateBasisPoints = 250, amountMinor = 1500L),
                    ReceiptTaxLine(name = "SGST", rateBasisPoints = 250, amountMinor = 1500L),
                ),
                rawOcrText = "RAW OCR SECRET",
            ),
        )
        val receiptWithoutItems = Expense(
            id = 9L,
            amountMinor = 5000L,
            currencyCode = "INR",
            merchant = "Cafe",
            note = null,
            occurredAt = Instant.parse("2026-12-09T09:00:00Z"),
            receipt = ReceiptDetails(
                merchant = "Cafe",
                totalAmountMinor = 5000L,
                occurredAt = Instant.parse("2026-12-09T09:00:00Z"),
                currencyCode = "INR",
                items = emptyList(),
                rawOcrText = "",
            ),
        )
        val manualExpense = Expense(
            id = 8L,
            amountMinor = 123450L,
            currencyCode = "INR",
            merchant = "Metro Station",
            note = "Monthly pass",
            occurredAt = Instant.parse("2026-12-08T08:00:00Z"),
            category = "Transport",
        )

        val csv = ReceiptCsvExporter.toCsv(listOf(receiptExpense, receiptWithoutItems, manualExpense))
        val lines = csv.lines()

        assertEquals(4, lines.size)

        val row1 = parseCsvLine(lines[1])
        assertEquals(25, row1.size)
        assertEquals("2026-12-10T12:30:00Z", row1[0])
        assertEquals("Donebiryani Mane", row1[1])
        assertEquals("Food & Dining", row1[2])
        assertEquals("655.00", row1[3])
        assertEquals("INR", row1[4])
        assertEquals("600.00", row1[5])
        assertEquals("-20.00", row1[6])
        assertEquals("15.00", row1[7])
        assertEquals("30.00", row1[8])
        assertEquals("31.00", row1[9])
        assertEquals("-1.00", row1[10])
        assertEquals("655.00", row1[11])
        assertEquals("Card", row1[12])
        assertEquals("4242", row1[13])
        assertEquals("660.00", row1[14])
        assertEquals("5.00", row1[15])
        assertEquals("TXN-10", row1[16])
        assertEquals("ORD-9", row1[17])
        assertEquals("RCP-42", row1[18])
        assertEquals("T-5", row1[19])
        assertEquals("Asha", row1[20])
        assertEquals("4", row1[21])
        assertEquals(
            "Butter Chicken, Large (2 x 150.00 = 300.00); " +
                "Garlic Naan (3 = 120.00); " +
                "Lassi (40.00 = 40.00); " +
                "Croissant (140.00)",
            row1[22],
        )
        assertEquals("CGST 2.5% = 15.00; SGST 2.5% = 15.00", row1[23])
        assertEquals("Team lunch, Friday", row1[24])
        assertTrue(!csv.contains("RAW OCR SECRET"))

        val row2 = parseCsvLine(lines[2])
        assertEquals(25, row2.size)
        assertEquals("Cafe", row2[1])
        assertEquals("", row2[2])
        assertEquals("0", row2[21])
        assertEquals("", row2[22])

        val row3 = parseCsvLine(lines[3])
        assertEquals(25, row3.size)
        assertEquals("2026-12-08T08:00:00Z", row3[0])
        assertEquals("Metro Station", row3[1])
        assertEquals("Transport", row3[2])
        assertEquals("1234.50", row3[3])
        assertEquals("INR", row3[4])
        for (receiptColumnIndex in 5..23) {
            assertEquals("Expected blank receipt col $receiptColumnIndex", "", row3[receiptColumnIndex])
        }
        assertEquals("Monthly pass", row3[24])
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
