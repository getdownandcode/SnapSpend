package com.getdownandcode.snapspend.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptDetailsTest {

    @Test
    fun `parseQuantityMilli and formatQuantityMilli round-trip valid values`() {
        assertEquals(2000L, parseQuantityMilli("2"))
        assertEquals(500L, parseQuantityMilli("0.5"))
        assertEquals(2250L, parseQuantityMilli("2.25"))
        assertNull(parseQuantityMilli("0"))
        assertNull(parseQuantityMilli("-1"))
        assertNull(parseQuantityMilli("1."))

        assertEquals("2", formatQuantityMilli(2000L))
        assertEquals("0.5", formatQuantityMilli(500L))
        assertEquals("2.25", formatQuantityMilli(2250L))
    }

    @Test
    fun `parseRateBasisPoints and formatRateBasisPoints validate and format percents`() {
        assertEquals(250, parseRateBasisPoints("2.5"))
        assertEquals(250, parseRateBasisPoints("2.5%"))
        assertEquals(1800, parseRateBasisPoints("18"))
        assertEquals(0, parseRateBasisPoints("0"))
        assertNull(parseRateBasisPoints(""))
        assertNull(parseRateBasisPoints("-2.5"))
        assertNull(parseRateBasisPoints("2."))
        assertNull(parseRateBasisPoints("2.555"))
        assertNull(parseRateBasisPoints("2.5a"))

        assertEquals("2.5", formatRateBasisPoints(250))
        assertEquals("12.5", formatRateBasisPoints(1250))
        assertEquals("18", formatRateBasisPoints(1800))
    }
}
