package com.getdownandcode.snapspend.domain.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyParserTest {

    @Test
    fun `parses valid decimal amounts`() {
        assertEquals(123450L, MoneyParser.parseToMinorUnits("1234.50", "INR"))
        assertEquals(123450L, MoneyParser.parseToMinorUnits("1234.5", "INR"))
        assertEquals(50L, MoneyParser.parseToMinorUnits("0.50", "INR"))
        assertEquals(5L, MoneyParser.parseToMinorUnits("0.05", "USD"))
        assertEquals(10000L, MoneyParser.parseToMinorUnits("100", "INR"))
        assertEquals(4275L, MoneyParser.parseToMinorUnits("  42.75  ", "INR"))
        assertEquals(100L, MoneyParser.parseToMinorUnits("100", "JPY"))
    }

    @Test
    fun `parses valid grouping commas and rejects malformed commas`() {
        assertEquals(123450L, MoneyParser.parseToMinorUnits("1,234.5", "INR"))
        assertEquals(10000025L, MoneyParser.parseToMinorUnits("1,00,000.25", "INR"))
        assertEquals(1234L, MoneyParser.parseToMinorUnits("1,234", "JPY"))

        assertNull(MoneyParser.parseToMinorUnits(",100", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("100,", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("1,,000", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("100,.50", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("12.3,4", "INR"))
    }

    @Test
    fun `rejects missing leading digit and malformed decimal separators`() {
        assertNull(MoneyParser.parseToMinorUnits(".50", "INR"))
        assertNull(MoneyParser.parseToMinorUnits(".0", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("100.", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("12.34.56", "INR"))
    }

    @Test
    fun `rejects too many decimal places for INR and JPY`() {
        assertNull(MoneyParser.parseToMinorUnits("12.345", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("0.001", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("100.5", "JPY"))
        assertNull(MoneyParser.parseToMinorUnits("100.0", "JPY"))
    }

    @Test
    fun `rejects blank and null-like inputs`() {
        assertNull(MoneyParser.parseToMinorUnits("", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("   \t\n ", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("null", "INR"))
    }

    @Test
    fun `rejects symbols letters internal spaces signs and exponent notation`() {
        assertNull(MoneyParser.parseToMinorUnits("₹100", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("$10.00", "USD"))
        assertNull(MoneyParser.parseToMinorUnits("100 INR", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("1 000", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("12a", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("-10", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("+10", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("1e3", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("1E2", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("١٢٣", "INR"))
    }

    @Test
    fun `parses zero and detects Long overflow`() {
        assertEquals(0L, MoneyParser.parseToMinorUnits("0", "INR"))
        assertEquals(0L, MoneyParser.parseToMinorUnits("0.00", "INR"))
        assertEquals(0L, MoneyParser.parseToMinorUnits("0", "JPY"))

        assertEquals(Long.MAX_VALUE, MoneyParser.parseToMinorUnits("92233720368547758.07", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("92233720368547758.08", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("99999999999999999999", "INR"))
        assertNull(MoneyParser.parseToMinorUnits("9223372036854775808", "JPY"))
    }

    @Test
    fun `rejects unknown currency code`() {
        assertNull(MoneyParser.parseToMinorUnits("100", "ZZZ"))
    }
}
