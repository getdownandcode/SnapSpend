package com.getdownandcode.snapspend.domain.model

/** Predefined single-select expense categories stored as plain strings on [Expense.category]. */
object ExpenseCategories {
    const val FOOD_AND_DINING = "Food & Dining"
    const val GROCERIES = "Groceries"
    const val TRANSPORT = "Transport"
    const val SHOPPING = "Shopping"
    const val BILLS_AND_UTILITIES = "Bills & Utilities"
    const val HEALTH = "Health"
    const val ENTERTAINMENT = "Entertainment"
    const val TRAVEL = "Travel"
    const val OTHER = "Other"

    val all: List<String> = listOf(
        FOOD_AND_DINING,
        GROCERIES,
        TRANSPORT,
        SHOPPING,
        BILLS_AND_UTILITIES,
        HEALTH,
        ENTERTAINMENT,
        TRAVEL,
        OTHER,
    )

    /** Trims [raw] to null when blank and matches known category casing when present. */
    fun normalizeOrNull(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return all.firstOrNull { it.equals(trimmed, ignoreCase = true) } ?: trimmed
    }
}
