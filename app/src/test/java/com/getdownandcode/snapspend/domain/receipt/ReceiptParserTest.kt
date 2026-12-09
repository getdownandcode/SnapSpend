package com.getdownandcode.snapspend.domain.receipt

import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptParserTest {

    @Test
    fun `detects merchant on first line and total amount`() {
        val rawText = """
            Blue Tokai Coffee
            Cold Brew        180.00
            Croissant        120.00
            TOTAL            300.00
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Blue Tokai Coffee", parsed.merchant)
        assertEquals(30000L, parsed.totalAmountMinor)
        assertEquals("INR", parsed.currencyCode)
        assertEquals(rawText, parsed.rawText)
    }

    @Test
    fun `skips tax invoice headers and preserves normalized merchant case`() {
        val rawText = """
            TAX INVOICE:
            Cash Memo -
              Fresh   Mart   Supermarket
            Items total      450.50
            TOTAL            450.50
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Fresh Mart Supermarket", parsed.merchant)
        assertEquals(45050L, parsed.totalAmountMinor)
    }

    @Test
    fun `skips gstin phone email date and time lines before merchant`() {
        val rawText = """
            GSTIN: 29ABCDE1234F1Z5
            FSSAI 11223344556677
            Phone: 9876543210
            receipt@cafe.example
            www.cafe.example
            12/08/2026
            14:35
            123456
            Third Wave   Roasters
            TOTAL 420.00
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Third Wave Roasters", parsed.merchant)
        assertEquals(42000L, parsed.totalAmountMinor)
    }

    @Test
    fun `skips lowercase fragments and url lines before merchant`() {
        val rawText = """
            mant&imgurl=https%3A%2F%2Fexample
            communi. A Motion Sites Pre...
            elp Center
            Main Street Restaurant
            Club Sandwich      8.00
            TOTAL              8.00
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Main Street Restaurant", parsed.merchant)
        assertEquals(800L, parsed.totalAmountMinor)
    }

    @Test
    fun `prefers grand total over subtotal tax and change`() {
        val rawText = """
            Spice Garden
            Subtotal         800.00
            CGST 2.5%         20.00
            SGST 2.5%         20.00
            TOTAL            840.00
            GRAND TOTAL      840.00
            Cash Tendered  1,000.00
            Change           160.00
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Spice Garden", parsed.merchant)
        assertEquals(84000L, parsed.totalAmountMinor)
    }

    @Test
    fun `skips subtotal when matching total label`() {
        val rawText = """
            Corner Bakery
            SUB TOTAL        200.00
            SUBTOTAL         200.00
            TOTAL            250
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Corner Bakery", parsed.merchant)
        assertEquals(25000L, parsed.totalAmountMinor)
    }

    @Test
    fun `parses integer total for INR and JPY`() {
        val rawText = """
            Metro Station
            TOTAL 250
        """.trimIndent()

        val parsedInr = ReceiptParser.parse(rawText)
        val parsedJpy = ReceiptParser.parse(rawText, currencyCode = " jpy ")

        assertEquals(25000L, parsedInr.totalAmountMinor)
        assertEquals("INR", parsedInr.currencyCode)
        assertEquals(250L, parsedJpy.totalAmountMinor)
        assertEquals("JPY", parsedJpy.currencyCode)
    }

    @Test
    fun `detects amount due label`() {
        val rawText = """
            City Pharmacy
            Discount 25.00
            AMOUNT DUE: Rs. 675.25
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("City Pharmacy", parsed.merchant)
        assertEquals(67525L, parsed.totalAmountMinor)
    }

    @Test
    fun `uses amount label when no total label exists`() {
        val rawText = """
            Quick Mart
            Sub Total 100.00
            Bill Amount 145.75
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Quick Mart", parsed.merchant)
        assertEquals(14575L, parsed.totalAmountMinor)
    }

    @Test
    fun `uses largest decimal fallback while ignoring cash tendered and change lines`() {
        val rawText = """
            Aroma Kitchen
            Order 99999
            Pasta            240.00
            Coffee           110.00
            Payable          350.00
            Cash Tendered    500.00
            Cash Received    500.00
            Change           150.00
            Discount          50.00
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Aroma Kitchen", parsed.merchant)
        assertEquals(35000L, parsed.totalAmountMinor)
    }

    @Test
    fun `parses indian rupee grouping format`() {
        val rawText = """
            Electronics Hub
            GRAND TOTAL ₹1,00,000.00
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Electronics Hub", parsed.merchant)
        assertEquals(10000000L, parsed.totalAmountMinor)
    }

    @Test
    fun `blank text returns nulls and falls back invalid currency to INR`() {
        val rawText = "   \n\t  "

        val parsed = ReceiptParser.parse(rawText, currencyCode = "ZZZ")

        assertNull(parsed.merchant)
        assertNull(parsed.totalAmountMinor)
        assertEquals("INR", parsed.currencyCode)
        assertEquals(rawText, parsed.rawText)
    }

    @Test
    fun `returns null total when no positive valid amount is present`() {
        val rawText = """
            Green Leaf Store
            Items: 3
            TOTAL 0.00
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals("Green Leaf Store", parsed.merchant)
        assertNull(parsed.totalAmountMinor)
    }

    @Test
    fun `parses main street restaurant receipt with subtotal tax tip total items order id visa and date`() {
        val rawText = """
            Main Street Restaurant
            632 Broadway, Suite 528
            04/07/2017 11:36 AM
            Order No: #ORD-4419
            Club Sandwich x2         $16.00
            2 x Iced Tea              $6.00
            Brownie 2                 $8.00
            Sub Total                $30.00
            Tax                       $2.63
            Tip                       $4.50
            Total                    $37.13
            Paid by Visa ****1234
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText, currencyCode = "USD")

        assertEquals("Main Street Restaurant", parsed.merchant)
        assertEquals(3000L, parsed.subtotalAmountMinor)
        assertEquals(263L, parsed.taxAmountMinor)
        assertEquals(450L, parsed.tipAmountMinor)
        assertEquals(3713L, parsed.totalAmountMinor)
        assertEquals("ORD-4419", parsed.receiptNumber)
        assertEquals("Visa", parsed.paymentMethod)
        assertEquals(
            LocalDateTime.of(2017, 7, 4, 11, 36).atZone(ZoneId.systemDefault()).toInstant(),
            parsed.occurredAt,
        )
        assertEquals(
            listOf(
                ReceiptLineItem(name = "Club Sandwich", quantity = 2, amountMinor = 1600L),
                ReceiptLineItem(name = "Iced Tea", quantity = 2, amountMinor = 600L),
                ReceiptLineItem(name = "Brownie", quantity = 2, amountMinor = 800L),
            ),
            parsed.items,
        )
    }

    @Test
    fun `parses indian cafe gst receipt with cgst sgst upi txn id and iso date`() {
        val rawText = """
            TAX INVOICE
            Blue Tokai Coffee Roasters
            GSTIN: 29AABCB1234E1Z2
            Bill No: BT-2026-991
            Txn ID: #UPI99887766
            2026-12-08 18:45:10
            Pour Over Coffee x 2   ₹360.00
            Croissant               ₹140.00
            Sub Total               ₹500.00
            CGST 2.5%                ₹12.50
            SGST 2.5%                ₹12.50
            Grand Total             ₹525.00
            Paid via UPI
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText, currencyCode = "INR")

        assertEquals("Blue Tokai Coffee Roasters", parsed.merchant)
        assertEquals(50000L, parsed.subtotalAmountMinor)
        assertEquals(2500L, parsed.taxAmountMinor)
        assertNull(parsed.tipAmountMinor)
        assertEquals(52500L, parsed.totalAmountMinor)
        assertEquals("UPI99887766", parsed.transactionId)
        assertEquals("BT-2026-991", parsed.receiptNumber)
        assertEquals("UPI", parsed.paymentMethod)
        assertEquals(
            LocalDateTime.of(2026, 12, 8, 18, 45, 10).atZone(ZoneId.systemDefault()).toInstant(),
            parsed.occurredAt,
        )
        assertEquals(
            listOf(
                ReceiptLineItem(name = "Pour Over Coffee", quantity = 2, amountMinor = 36000L),
                ReceiptLineItem(name = "Croissant", quantity = null, amountMinor = 14000L),
            ),
            parsed.items,
        )
    }

    @Test
    fun `total tax takes precedence over individual tax lines`() {
        val rawText = """
            Metro Bistro
            Pasta                    200.00
            CGST 2.5%                 5.00
            SGST 2.5%                 5.00
            TOTAL TAX                10.00
            TOTAL                   210.00
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals(1000L, parsed.taxAmountMinor)
        assertEquals(21000L, parsed.totalAmountMinor)
        assertEquals(1, parsed.items.size)
    }

    @Test
    fun `ignores non-item label lines and integer address numbers for decimal currencies`() {
        val rawText = """
            Urban Kitchen
            Suite 528
            Discount                  10.00
            Round Off                  0.50
            Cold Coffee                120.00
            Gratuity                  15.00
            Cash Received            200.00
            Change                    80.00
            Total                    124.50
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals(1500L, parsed.tipAmountMinor)
        assertEquals(
            listOf(ReceiptLineItem(name = "Cold Coffee", quantity = null, amountMinor = 12000L)),
            parsed.items,
        )
    }

    @Test
    fun `parses jpy items without decimals and coerces invalid quantities to null`() {
        val rawText = """
            Tokyo Ramen
            Ramen x0                   950
            Gyoza 1000                 400
            Matcha x3                 1200
            TOTAL                     2550
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText, currencyCode = "JPY")

        assertEquals(
            listOf(
                ReceiptLineItem(name = "Ramen", quantity = null, amountMinor = 950L),
                ReceiptLineItem(name = "Gyoza 1000", quantity = null, amountMinor = 400L),
                ReceiptLineItem(name = "Matcha", quantity = 3, amountMinor = 1200L),
            ),
            parsed.items,
        )
    }

    @Test
    fun `detects payment methods by priority and excludes cash memo and cash received`() {
        assertEquals(
            "Cash",
            ReceiptParser.parse("Cafe\nCash 50.00").paymentMethod,
        )
        assertNull(
            ReceiptParser.parse("Cash Memo\nCafe\nCash Received 50.00").paymentMethod,
        )
        assertEquals(
            "UPI",
            ReceiptParser.parse("Cafe\nPaid by Visa\nUPI Ref 12345").paymentMethod,
        )
        assertEquals(
            "Mastercard",
            ReceiptParser.parse("Cafe\nMastercard Debit Card").paymentMethod,
        )
        assertEquals(
            "Amex",
            ReceiptParser.parse("Cafe\nAmerican Express Card").paymentMethod,
        )
        assertEquals(
            "Debit card",
            ReceiptParser.parse("Cafe\nDebit Card Payment").paymentMethod,
        )
        assertEquals(
            "Credit card",
            ReceiptParser.parse("Cafe\nCredit Card Payment").paymentMethod,
        )
    }

    @Test
    fun `parses month name two-digit year and skips invalid dates`() {
        val rawText = """
            Book Nook
            31/02/2026
            8 Dec 26 9:05 PM
            Novel                    350.00
            TOTAL                    350.00
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals(
            LocalDateTime.of(2026, 12, 8, 21, 5).atZone(ZoneId.systemDefault()).toInstant(),
            parsed.occurredAt,
        )
        assertTrue(parsed.items.size == 1)

        val nineties = ReceiptParser.parse("Archive Shop\n15-Jan-99\nTOTAL 10.00")
        assertEquals(
            LocalDate.of(1999, 1, 15).atStartOfDay(ZoneId.systemDefault()).toInstant(),
            nineties.occurredAt,
        )
    }
}
