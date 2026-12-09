package com.getdownandcode.snapspend.domain.dashboard

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.money.SupportedCurrencies
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

data class CurrencyTotal(
    val currencyCode: String,
    val allTimeMinor: Long,
    val thisMonthMinor: Long,
    val expenseCount: Int,
)

object DashboardTotalsCalculator {
    fun compute(expenses: List<Expense>, now: Instant, zoneId: ZoneId): List<CurrencyTotal> {
        val currentMonth = YearMonth.from(now.atZone(zoneId))

        return expenses
            .groupBy { normalizeCurrencyCode(it.currencyCode) }
            .map { (currencyCode, group) ->
                CurrencyTotal(
                    currencyCode = currencyCode,
                    allTimeMinor = group.sumOf { it.amountMinor },
                    thisMonthMinor = group
                        .filter { expense ->
                            YearMonth.from(expense.occurredAt.atZone(zoneId)) == currentMonth
                        }
                        .sumOf { it.amountMinor },
                    expenseCount = group.size,
                )
            }
            .sortedBy { it.currencyCode }
    }

    private fun normalizeCurrencyCode(currencyCode: String): String =
        currencyCode.trim()
            .uppercase(Locale.ROOT)
            .ifEmpty { SupportedCurrencies.DEFAULT_CURRENCY_CODE }
}
