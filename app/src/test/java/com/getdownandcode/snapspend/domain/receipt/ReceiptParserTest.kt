package com.getdownandcode.snapspend.domain.receipt

import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.model.ReceiptTaxLine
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
        assertEquals(rawText, parsed.rawOcrText)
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
        assertEquals(rawText, parsed.rawOcrText)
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
        assertEquals("ORD-4419", parsed.orderNumber)
        assertEquals("Visa", parsed.paymentMethod)
        assertEquals(
            LocalDateTime.of(2017, 7, 4, 11, 36).atZone(ZoneId.systemDefault()).toInstant(),
            parsed.occurredAt,
        )
        assertEquals(
            listOf(
                ReceiptLineItem(description = "Club Sandwich", quantityMilli = 2000L, lineTotalMinor = 1600L),
                ReceiptLineItem(description = "Iced Tea", quantityMilli = 2000L, lineTotalMinor = 600L),
                ReceiptLineItem(description = "Brownie", quantityMilli = 2000L, lineTotalMinor = 800L),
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
                ReceiptLineItem(description = "Pour Over Coffee", quantityMilli = 2000L, lineTotalMinor = 36000L),
                ReceiptLineItem(description = "Croissant", quantityMilli = null, lineTotalMinor = 14000L),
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
            listOf(ReceiptLineItem(description = "Cold Coffee", quantityMilli = null, lineTotalMinor = 12000L)),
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
                ReceiptLineItem(description = "Ramen", quantityMilli = null, lineTotalMinor = 950L),
                ReceiptLineItem(description = "Gyoza 1000", quantityMilli = null, lineTotalMinor = 400L),
                ReceiptLineItem(description = "Matcha", quantityMilli = 3000L, lineTotalMinor = 1200L),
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

    @Test
    fun `row reconstruction pairs label segment with right-column amount on same visual row`() {
        val lines = listOf(
            OcrLine("5.13", left = 420, top = 504, right = 500, bottom = 534),
            OcrLine("Donebiryani Mane", left = 40, top = 40, right = 360, bottom = 90),
            OcrLine("CGST@2.5 2.5%", left = 40, top = 500, right = 240, bottom = 530),
            OcrLine("SGST@2.5 2.5%", left = 40, top = 540, right = 240, bottom = 570),
            OcrLine("5.13", left = 420, top = 544, right = 500, bottom = 574),
            OcrLine("Grand Total", left = 40, top = 590, right = 220, bottom = 620),
            OcrLine("210.26", left = 400, top = 592, right = 500, bottom = 622),
        )

        val parsed = ReceiptParser.parseOcrLines(lines, currencyCode = "INR")

        assertEquals(1026L, parsed.taxAmountMinor)
        assertEquals(21026L, parsed.totalAmountMinor)
        assertTrue(parsed.rawOcrText.contains("CGST@2.5 2.5% 5.13"))
        assertTrue(parsed.rawOcrText.contains("SGST@2.5 2.5% 5.13"))
    }

    @Test
    fun `row reconstruction does not merge lines with at most 30 percent vertical overlap`() {
        val lines = listOf(
            OcrLine("Cafe Aroma", left = 20, top = 20, right = 220, bottom = 60),
            OcrLine("Latte", left = 20, top = 100, right = 120, bottom = 120),
            // overlap = 120 - 114 = 6; smaller height = 20 -> 30% (not > 30%)
            OcrLine("150.00", left = 300, top = 114, right = 400, bottom = 134),
            OcrLine("Total 150.00", left = 20, top = 160, right = 200, bottom = 180),
        )

        val parsed = ReceiptParser.parseOcrLines(lines, currencyCode = "INR")

        assertEquals("Cafe Aroma\nLatte\n150.00\nTotal 150.00", parsed.rawOcrText)
        assertEquals(
            listOf(ReceiptLineItem(description = "Latte", quantityMilli = null, lineTotalMinor = 15000L)),
            parsed.items,
        )
    }

    @Test
    fun `merchant prefers tallest valid line excluding PAID and WELCOME and breaks ties by earliest`() {
        val tallerWins = ReceiptParser.parseOcrLines(
            listOf(
                OcrLine("PAID", left = 180, top = 10, right = 340, bottom = 90),
                OcrLine("WELCOME", left = 140, top = 95, right = 380, bottom = 165),
                OcrLine("Tax Invoice", left = 40, top = 170, right = 260, bottom = 210),
                OcrLine("Swiggy Order", left = 40, top = 215, right = 240, bottom = 235),
                OcrLine("Donebiryani Mane", left = 40, top = 245, right = 420, bottom = 295),
                OcrLine("TOTAL 215.00", left = 40, top = 320, right = 240, bottom = 345),
            ),
        )
        assertEquals("Donebiryani Mane", tallerWins.merchant)

        val tieBreaksFirst = ReceiptParser.parseOcrLines(
            listOf(
                OcrLine("First Bakery", left = 40, top = 20, right = 260, bottom = 60),
                OcrLine("Second Kitchen", left = 40, top = 80, right = 280, bottom = 120),
                OcrLine("TOTAL 100.00", left = 40, top = 140, right = 200, bottom = 160),
            ),
        )
        assertEquals("First Bakery", tieBreaksFirst.merchant)
    }

    @Test
    fun `parses swiggy thermal receipt end to end with reconciled total when grand total misread`() {
        val swiggyBaseLines = listOf(
            OcrLine("PAID", left = 200, top = 20, right = 340, bottom = 90),
            OcrLine("TAX INVOICE", left = 170, top = 100, right = 370, bottom = 126),
            OcrLine("Swiggy", left = 40, top = 135, right = 140, bottom = 158),
            OcrLine("Donebiryani Mane", left = 40, top = 165, right = 420, bottom = 220),
            OcrLine("10/12/2026 12:22", left = 40, top = 230, right = 240, bottom = 252),
            OcrLine("Order No: 23412", left = 40, top = 260, right = 220, bottom = 282),
            OcrLine("Item", left = 40, top = 295, right = 110, bottom = 315),
            OcrLine("Qty", left = 260, top = 295, right = 300, bottom = 315),
            OcrLine("Price", left = 320, top = 295, right = 380, bottom = 315),
            OcrLine("Amount", left = 410, top = 295, right = 500, bottom = 315),
            // Numbers on first visual row, 4-line wrapped item name
            OcrLine("Butter", left = 40, top = 325, right = 120, bottom = 345),
            OcrLine("1", left = 270, top = 326, right = 290, bottom = 346),
            OcrLine("300.00", left = 320, top = 326, right = 390, bottom = 346),
            OcrLine("300.00", left = 420, top = 326, right = 500, bottom = 346),
            OcrLine("Garlic", left = 40, top = 352, right = 120, bottom = 372),
            OcrLine("Pepper Chicken", left = 40, top = 378, right = 210, bottom = 398),
            OcrLine("Boneless", left = 40, top = 404, right = 150, bottom = 424),
            OcrLine("Sub Total", left = 40, top = 445, right = 160, bottom = 465),
            OcrLine("300.00", left = 420, top = 446, right = 500, bottom = 466),
            OcrLine("Discount", left = 40, top = 475, right = 150, bottom = 495),
            OcrLine("-95.00", left = 420, top = 476, right = 500, bottom = 496),
            OcrLine("CGST@2.5 2.5%", left = 40, top = 505, right = 220, bottom = 525),
            OcrLine("5.13", left = 440, top = 506, right = 500, bottom = 526),
            OcrLine("SGST@2.5 2.5%", left = 40, top = 535, right = 220, bottom = 555),
            OcrLine("5.13", left = 440, top = 536, right = 500, bottom = 556),
            OcrLine("Round Off", left = 40, top = 565, right = 160, bottom = 585),
            OcrLine("-0.26", left = 435, top = 566, right = 500, bottom = 586),
        )

        val misreadTotalLines = swiggyBaseLines + listOf(
            OcrLine("Grand Totai", left = 40, top = 598, right = 210, bottom = 622),
            OcrLine("15.00", left = 430, top = 599, right = 500, bottom = 623),
        )
        val parsedMisread = ReceiptParser.parseOcrLines(misreadTotalLines, currencyCode = "INR")

        assertEquals("Donebiryani Mane", parsedMisread.merchant)
        assertEquals(1, parsedMisread.items.size)
        val item = parsedMisread.items.single()
        assertEquals(1000L, item.quantityMilli)
        assertEquals(30000L, item.unitPriceMinor)
        assertEquals(30000L, item.lineTotalMinor)
        assertEquals(
            listOf(
                ReceiptTaxLine(name = "CGST", rateBasisPoints = 250, amountMinor = 513L),
                ReceiptTaxLine(name = "SGST", rateBasisPoints = 250, amountMinor = 513L),
            ),
            parsedMisread.taxLines,
        )
        assertTrue(item.description.contains("Butter"))
        assertTrue(item.description.contains("Pepper Chicken"))
        assertEquals(30000L, parsedMisread.subtotalAmountMinor)
        assertEquals(-9500L, parsedMisread.discountAmountMinor)
        assertEquals(1026L, parsedMisread.taxAmountMinor)
        assertEquals(-26L, parsedMisread.roundOffMinor)
        assertEquals("23412", parsedMisread.orderNumber)
        assertEquals(
            LocalDateTime.of(2026, 12, 10, 12, 22).atZone(ZoneId.systemDefault()).toInstant(),
            parsedMisread.occurredAt,
        )
        assertEquals(21500L, parsedMisread.totalAmountMinor)

        val accurateTotalLines = swiggyBaseLines + listOf(
            OcrLine("Grand Totai", left = 40, top = 598, right = 210, bottom = 622),
            OcrLine("215.00", left = 420, top = 599, right = 500, bottom = 623),
        )
        val parsedAccurate = ReceiptParser.parseOcrLines(accurateTotalLines, currencyCode = "INR")
        assertEquals(21500L, parsedAccurate.totalAmountMinor)
    }

    @Test
    fun `parses wrapped item with numbers on following line and numbers on first line`() {
        val pendingNamePath = ReceiptParser.parseOcrLines(
            listOf(
                OcrLine("Spice Box", left = 20, top = 20, right = 200, bottom = 60),
                OcrLine("ITEM QTY PRICE AMOUNT", left = 20, top = 80, right = 420, bottom = 100),
                OcrLine("Butter Garlic", left = 20, top = 110, right = 180, bottom = 130),
                OcrLine("Pepper Chicken", left = 20, top = 135, right = 200, bottom = 155),
                OcrLine("1 300.00 300.00", left = 240, top = 160, right = 420, bottom = 180),
                OcrLine("TOTAL 300.00", left = 20, top = 200, right = 220, bottom = 220),
            ),
        )
        assertEquals(
            listOf(
                ReceiptLineItem(
                    description = "Butter Garlic Pepper Chicken",
                    quantityMilli = 1000L,
                    unitPriceMinor = 30000L,
                    lineTotalMinor = 30000L,
                ),
            ),
            pendingNamePath.items,
        )

        val appendPathNumbersOnlyFirstRow = ReceiptParser.parseOcrLines(
            listOf(
                OcrLine("Spice Box", left = 20, top = 20, right = 200, bottom = 60),
                OcrLine("ITEM QTY PRICE AMOUNT", left = 20, top = 80, right = 420, bottom = 100),
                OcrLine("1 300.00 300.00", left = 240, top = 110, right = 420, bottom = 130),
                OcrLine("Butter Garlic", left = 20, top = 135, right = 180, bottom = 155),
                OcrLine("Pepper Chicken", left = 20, top = 160, right = 200, bottom = 180),
                OcrLine("TOTAL 300.00", left = 20, top = 200, right = 220, bottom = 220),
            ),
        )
        assertEquals(
            listOf(
                ReceiptLineItem(
                    description = "Butter Garlic Pepper Chicken",
                    quantityMilli = 1000L,
                    unitPriceMinor = 30000L,
                    lineTotalMinor = 30000L,
                ),
            ),
            appendPathNumbersOnlyFirstRow.items,
        )
    }

    @Test
    fun `supports 2-line lookahead for split labels, fuzzy TOTAI, ONLINE payment, and signed round-off`() {
        val rawText = """
            Biryani House
            Sub T0tal
            300.00
            Discount
            -95.00
            CGST@2.5 2.5%
            SGST@2.5 2.5%
            5.13
            5.13
            Round-Off
            0.26
            Grand Totai
            215.52
            Paid Online
        """.trimIndent()

        val parsed = ReceiptParser.parse(rawText)

        assertEquals(30000L, parsed.subtotalAmountMinor)
        assertEquals(-9500L, parsed.discountAmountMinor)
        assertEquals(1026L, parsed.taxAmountMinor)
        assertEquals(26L, parsed.roundOffMinor)
        assertEquals(21552L, parsed.totalAmountMinor)
        assertEquals("Online", parsed.paymentMethod)

        val fuzzyRoundOffIgnored = ReceiptParser.parse("Shop\nRGIND OFF -0.50\nTOTAL 100.00")
        assertNull(fuzzyRoundOffIgnored.roundOffMinor)
    }

    @Test
    fun `detects online payment before card and cash rules and respects integer price token`() {
        val onlineBeforeCard = ReceiptParser.parse("Cafe\nOnline Card Payment\nTOTAL 50.00")
        assertEquals("Online", onlineBeforeCard.paymentMethod)

        val upiBeatsOnline = ReceiptParser.parse("Cafe\nOnline UPI Payment\nTOTAL 50.00")
        assertEquals("UPI", upiBeatsOnline.paymentMethod)

        val integerPrice = ReceiptParser.parseOcrLines(
            listOf(
                OcrLine("Cafe", 10, 10, 100, 40),
                OcrLine("ITEM QTY PRICE AMOUNT", 10, 50, 300, 70),
                OcrLine("Paneer Tikka 2 150 300.00", 10, 80, 300, 100),
                OcrLine("TOTAL 300.00", 10, 120, 200, 140),
            ),
        )
        assertEquals(
            listOf(
                ReceiptLineItem(
                    "Paneer Tikka",
                    quantityMilli = 2000L,
                    unitPriceMinor = 15000L,
                    lineTotalMinor = 30000L,
                ),
            ),
            integerPrice.items,
        )
    }

    @Test
    fun `fallback single OcrLine with newlines preserves multi-line structure and reconciliation checks boundaries`() {
        val multilineFallback = ReceiptParser.parseOcrLines(
            listOf(
                OcrLine(
                    text = "Donebiryani Mane\nButter Chicken 300.00\nSub Total 300.00\nDiscount -95.00\nGrand Totai 15.00",
                    left = 0,
                    top = 0,
                    right = 0,
                    bottom = 0,
                ),
            ),
        )
        assertEquals("Donebiryani Mane", multilineFallback.merchant)
        assertEquals(20500L, multilineFallback.totalAmountMinor)

        // When labelled total >= computed / 2, keep labelled total
        val keepsReasonableLabel = ReceiptParser.parse(
            "Shop\nSub Total 300.00\nDiscount -95.00\nTotal 190.00",
        )
        assertEquals(19000L, keepsReasonableLabel.totalAmountMinor)

        // Without discount or round-off, reconciliation does not overwrite labelled total
        val noAdjustmentKeepsLabel = ReceiptParser.parse(
            "Shop\nSub Total 300.00\nTotal 15.00",
        )
        assertEquals(1500L, noAdjustmentKeepsLabel.totalAmountMinor)
    }

    @Test
    fun `merchant restricts candidates to first 10 logical lines and excludes summary tokens`() {
        val afterHeaderTallSummary = ReceiptParser.parseOcrLines(
            listOf(
                OcrLine("TAX INVOICE", left = 150, top = 10, right = 350, bottom = 30),
                OcrLine("Donebiryani Mane", left = 40, top = 40, right = 380, bottom = 80),
                OcrLine("10/12/2026 12:22", left = 40, top = 90, right = 240, bottom = 110),
                OcrLine("Order No: 23412", left = 40, top = 120, right = 220, bottom = 140),
                OcrLine("Item Qty Price Amount", left = 40, top = 150, right = 450, bottom = 170),
                OcrLine("Butter Chicken 1 300.00 300.00", left = 40, top = 180, right = 450, bottom = 200),
                OcrLine("Garlic Naan 2 40.00 80.00", left = 40, top = 210, right = 450, bottom = 230),
                OcrLine("Lassi 1 60.00 60.00", left = 40, top = 240, right = 450, bottom = 260),
                OcrLine("Raita 1 30.00 30.00", left = 40, top = 270, right = 450, bottom = 290),
                OcrLine("Sub Total 470.00", left = 40, top = 300, right = 450, bottom = 320),
                // Line 11+: tall summary-like row and tall non-summary row outside first 10 lines
                OcrLine("Total Qty: 5 Total Sub 470.00", left = 40, top = 340, right = 450, bottom = 430),
                OcrLine("Thank You Visit Again Soon", left = 40, top = 440, right = 450, bottom = 530),
            ),
        )
        assertEquals("Donebiryani Mane", afterHeaderTallSummary.merchant)

        val tallSummaryInsideHeaderExcluded = ReceiptParser.parseOcrLines(
            listOf(
                OcrLine("TAX INVOICE", left = 150, top = 10, right = 350, bottom = 30),
                OcrLine("Donebiryani Mane", left = 40, top = 40, right = 380, bottom = 80),
                OcrLine("Total Qty: 1 Total Sub 300.00", left = 40, top = 100, right = 450, bottom = 190),
                OcrLine("Subtotal 300.00", left = 40, top = 200, right = 450, bottom = 290),
                OcrLine("Sub Total 300.00", left = 40, top = 300, right = 450, bottom = 390),
                OcrLine("Grand Summary", left = 40, top = 400, right = 450, bottom = 490),
                OcrLine("Discount Offer", left = 40, top = 500, right = 450, bottom = 590),
            ),
        )
        assertEquals("Donebiryani Mane", tallSummaryInsideHeaderExcluded.merchant)

        val rawTextOnlyFirstTenLines = ReceiptParser.parse(
            """
            TAX INVOICE
            10/12/2026
            12:22
            GSTIN: 29AABCB1234E1Z2
            Phone: 9876543210
            Total 100.00
            Subtotal 90.00
            Sub Total 90.00
            Qty 1
            Discount 10.00
            Late Merchant On Line Eleven
            """.trimIndent(),
        )
        assertNull(rawTextOnlyFirstTenLines.merchant)
    }

    @Test
    fun `header and footer zones extract address phone gstin card tendered and change`() {
        val parsed = ReceiptParser.parse(
            """
            Fresh Mart Supermarket
            12 MG Road, Bengaluru 560001
            Phone: +91 9876543210
            GSTIN: 29AABCB1234E1Z2
            Milk 1L 2 60.00 120.00
            Bread 50.00
            Subtotal 170.00
            TOTAL 170.00
            Cash Tendered 200.00
            Change 30.00
            Paid by Card ****1234
            """.trimIndent(),
        )

        assertEquals("Fresh Mart Supermarket", parsed.merchant)
        assertEquals("12 MG Road, Bengaluru 560001", parsed.merchantAddress)
        assertEquals("+919876543210", parsed.merchantPhone)
        assertEquals("29AABCB1234E1Z2", parsed.merchantTaxId)
        assertEquals(17000L, parsed.totalAmountMinor)
        assertEquals(20000L, parsed.amountTenderedMinor)
        assertEquals(3000L, parsed.changeGivenMinor)
        assertEquals("1234", parsed.cardLast4)
        assertTrue(parsed.rawOcrText.contains("Fresh Mart"))
        assertTrue(parsed.items.none { it.description.contains("Fresh Mart") })
    }

    @Test
    fun `decimal quantity per item discount and service charge are parsed`() {
        val parsed = ReceiptParser.parse(
            """
            Spice Route Restaurant
            Basmati Rice 0.5 400.00 200.00
            Dal Tadka 1 250.00 250.00
            Discount 50.00
            Subtotal 450.00
            Service Charge 45.00
            TOTAL 445.00
            """.trimIndent(),
        )

        val rice = parsed.items.firstOrNull { it.description.contains("Basmati") }
        assertEquals(500L, rice?.quantityMilli)
        assertEquals(40000L, rice?.unitPriceMinor)
        assertEquals(20000L, rice?.lineTotalMinor)
        val dal = parsed.items.firstOrNull { it.description.contains("Dal") }
        assertEquals(1000L, dal?.quantityMilli)
        assertEquals(25000L, dal?.unitPriceMinor)
        assertEquals(5000L, dal?.discountMinor)
        assertEquals(45000L, parsed.subtotalAmountMinor)
        assertEquals(4500L, parsed.serviceChargeAmountMinor)
        assertEquals(44500L, parsed.totalAmountMinor)
    }

    @Test
    fun `fuel receipt without tax parses item and total with no tax lines`() {
        val parsed = ReceiptParser.parse(
            """
            National Highway Fuel Point
            Petrol 5.00 82.50 412.50
            TOTAL 412.50
            Paid by Card ****9876
            """.trimIndent(),
        )

        assertEquals("National Highway Fuel Point", parsed.merchant)
        assertEquals(41250L, parsed.totalAmountMinor)
        assertNull(parsed.taxAmountMinor)
        assertTrue(parsed.taxLines.isEmpty())
        assertEquals(1, parsed.items.size)
        assertEquals(5000L, parsed.items.single().quantityMilli)
        assertEquals("9876", parsed.cardLast4)
    }

    @Test
    fun `confidence is high for exact total label and low for fallback total`() {
        val exact = ReceiptParser.parse("Cafe\nCoffee 100.00\nTOTAL 100.00")
        assertTrue(
            "exact total confidence was ${exact.confidence["total"]}",
            (exact.confidence["total"] ?: 0f) >= 0.9f,
        )

        val fallback = ReceiptParser.parse("Cafe\nCoffee 100.00\nTea 50.00")
        assertTrue(
            "fallback total was ${fallback.totalAmountMinor} confidence ${fallback.confidence["total"]}",
            (fallback.confidence["total"] ?: 1f) <= 0.65f,
        )
    }
}
