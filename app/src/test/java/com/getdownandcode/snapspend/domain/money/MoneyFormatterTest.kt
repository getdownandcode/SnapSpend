package com.getdownandcode.snapspend.domain.money

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatterTest {

    @Test
    fun `formats grouping and padded fraction digits for INR`() {
        assertEquals("1,234.50", MoneyFormatter.formatAmount(123450L, "INR"))
        assertEquals("1,000,000.00", MoneyFormatter.formatAmount(100000000L, "INR"))
    }

    @Test
    fun `pads small amounts and zero properly`() {
        assertEquals("0.05", MoneyFormatter.formatAmount(5L, "USD"))
        assertEquals("0.50", MoneyFormatter.formatAmount(50L, "INR"))
        assertEquals("0.00", MoneyFormatter.formatAmount(0L, "INR"))
    }

    @Test
    fun `formats zero-fraction currency JPY without decimals`() {
        assertEquals("100", MoneyFormatter.formatAmount(100L, "JPY"))
        assertEquals("1,234,567", MoneyFormatter.formatAmount(1234567L, "JPY"))
        assertEquals("0", MoneyFormatter.formatAmount(0L, "JPY"))
    }

    @Test
    fun `formats plain amount without grouping separators`() {
        assertEquals("1234.50", MoneyFormatter.formatPlainAmount(123450L, "INR"))
        assertEquals("-95.00", MoneyFormatter.formatPlainAmount(-9500L, "INR"))
        assertEquals("1234567", MoneyFormatter.formatPlainAmount(1234567L, "JPY"))
    }
}
