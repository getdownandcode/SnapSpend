package com.getdownandcode.snapspend.domain.receipt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
