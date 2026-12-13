package com.getdownandcode.snapspend.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.model.ExpenseCategories

/** Maps a stored category key to its localized string resource, or falls back to [category]. */
@Composable
internal fun categoryDisplayLabel(category: String): String {
    val resId = when (category) {
        ExpenseCategories.FOOD_AND_DINING -> R.string.category_food_and_dining
        ExpenseCategories.GROCERIES -> R.string.category_groceries
        ExpenseCategories.TRANSPORT -> R.string.category_transport
        ExpenseCategories.SHOPPING -> R.string.category_shopping
        ExpenseCategories.BILLS_AND_UTILITIES -> R.string.category_bills_and_utilities
        ExpenseCategories.HEALTH -> R.string.category_health
        ExpenseCategories.ENTERTAINMENT -> R.string.category_entertainment
        ExpenseCategories.TRAVEL -> R.string.category_travel
        ExpenseCategories.OTHER -> R.string.category_other
        else -> null
    }
    return resId?.let { stringResource(it) } ?: category
}
