package com.getdownandcode.snapspend.domain.dashboard

import com.getdownandcode.snapspend.domain.model.Expense
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardTotalsCalculatorTest {

    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private val zoneId = ZoneOffset.UTC

    @Test
    fun `empty expenses produce no totals`() {
        val totals = DashboardTotalsCalculator.compute(emptyList(), now, zoneId)

        assertTrue(totals.isEmpty())
    }

    @Test
    fun `groups sums and counts expenses by currency`() {
        val expenses = listOf(
            expense(id = 1L, amountMinor = 10_000L, currencyCode = "INR"),
            expense(id = 2L, amountMinor = 2_500L, currencyCode = "INR"),
            expense(id = 3L, amountMinor = 1_999L, currencyCode = "USD"),
        )

        val totals = DashboardTotalsCalculator.compute(expenses, now, zoneId)

        assertEquals(2, totals.size)
        assertEquals(
            CurrencyTotal(
                currencyCode = "INR",
                allTimeMinor = 12_500L,
                thisMonthMinor = 12_500L,
                expenseCount = 2,
            ),
            totals.single { it.currencyCode == "INR" },
        )
        assertEquals(
            CurrencyTotal(
                currencyCode = "USD",
                allTimeMinor = 1_999L,
                thisMonthMinor = 1_999L,
                expenseCount = 1,
            ),
            totals.single { it.currencyCode == "USD" },
        )
    }

    @Test
    fun `this month excludes expenses from a previous month`() {
        val expenses = listOf(
            expense(
                id = 1L,
                amountMinor = 5_000L,
                currencyCode = "INR",
                occurredAt = Instant.parse("2026-12-02T08:00:00Z"),
            ),
            expense(
                id = 2L,
                amountMinor = 7_000L,
                currencyCode = "INR",
                occurredAt = Instant.parse("2026-11-30T23:30:00Z"),
            ),
            expense(
                id = 3L,
                amountMinor = 9_000L,
                currencyCode = "USD",
                occurredAt = Instant.parse("2026-11-01T00:00:00Z"),
            ),
        )

        val totals = DashboardTotalsCalculator.compute(expenses, now, zoneId)

        val inr = totals.single { it.currencyCode == "INR" }
        assertEquals(12_000L, inr.allTimeMinor)
        assertEquals(5_000L, inr.thisMonthMinor)
        assertEquals(2, inr.expenseCount)

        val usd = totals.single { it.currencyCode == "USD" }
        assertEquals(9_000L, usd.allTimeMinor)
        assertEquals(0L, usd.thisMonthMinor)
    }

    @Test
    fun `lowercase and blank currency codes normalize into the INR group`() {
        val expenses = listOf(
            expense(id = 1L, amountMinor = 1_000L, currencyCode = "INR"),
            expense(id = 2L, amountMinor = 2_000L, currencyCode = " inr "),
            expense(id = 3L, amountMinor = 3_000L, currencyCode = "   "),
        )

        val totals = DashboardTotalsCalculator.compute(expenses, now, zoneId)

        assertEquals(1, totals.size)
        assertEquals(
            CurrencyTotal(
                currencyCode = "INR",
                allTimeMinor = 6_000L,
                thisMonthMinor = 6_000L,
                expenseCount = 3,
            ),
            totals.single(),
        )
    }

    @Test
    fun `totals are sorted alphabetically by currency code`() {
        val expenses = listOf(
            expense(id = 1L, amountMinor = 100L, currencyCode = "USD"),
            expense(id = 2L, amountMinor = 200L, currencyCode = "AED"),
            expense(id = 3L, amountMinor = 300L, currencyCode = "INR"),
            expense(id = 4L, amountMinor = 400L, currencyCode = "EUR"),
        )

        val totals = DashboardTotalsCalculator.compute(expenses, now, zoneId)

        assertEquals(listOf("AED", "EUR", "INR", "USD"), totals.map { it.currencyCode })
    }

    private fun expense(
        id: Long,
        amountMinor: Long,
        currencyCode: String,
        occurredAt: Instant = Instant.parse("2026-12-05T09:00:00Z"),
    ): Expense = Expense(
        id = id,
        amountMinor = amountMinor,
        currencyCode = currencyCode,
        merchant = "Merchant $id",
        note = null,
        occurredAt = occurredAt,
    )
}
