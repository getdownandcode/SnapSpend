package com.getdownandcode.snapspend.ui.expenses

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseListScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun emptyState_displaysTitleAndSupportiveBody() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Empty,
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onExpenseClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EMPTY_STATE).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.empty_expenses_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.empty_expenses_body)).assertIsDisplayed()
    }

    @Test
    fun populatedList_rendersMerchantNoteAndFormattedAmount() {
        val expenses = listOf(
            Expense(
                id = 2L,
                amountMinor = 123450L,
                currencyCode = "INR",
                merchant = "Blue Tokai",
                note = "Morning coffee",
                occurredAt = Instant.parse("2026-12-08T07:00:00Z"),
            ),
            Expense(
                id = 1L,
                amountMinor = 5000L,
                currencyCode = "INR",
                merchant = "Metro",
                note = null,
                occurredAt = Instant.parse("2026-12-07T10:00:00Z"),
            ),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Content(expenses),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onExpenseClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EXPENSE_LIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.expenseItem(2L)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.expenseItem(1L)).assertIsDisplayed()
        composeTestRule.onNodeWithText("Blue Tokai").assertIsDisplayed()
        composeTestRule.onNodeWithText("Morning coffee").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            activity.getString(R.string.expense_amount_format, "INR", "1,234.50"),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("Metro").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            activity.getString(R.string.expense_amount_format, "INR", "50.00"),
        ).assertIsDisplayed()
    }

    @Test
    fun tappingFab_invokesAddExpenseCallback() {
        var clickCount = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Empty,
                    onAddExpenseClick = { clickCount++ },
                    onScanReceiptClick = {},
                    onExpenseClick = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.ADD_EXPENSE_FAB).performClick()
        assertEquals(1, clickCount)
    }

    @Test
    fun tappingTopBarScanButton_invokesScanCallback() {
        var scanClickCount = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Empty,
                    onAddExpenseClick = {},
                    onScanReceiptClick = { scanClickCount++ },
                    onExpenseClick = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.SCAN_RECEIPT_BUTTON).performClick()
        assertEquals(1, scanClickCount)
    }

    @Test
    fun tappingEmptyScanButton_invokesScanCallback() {
        var scanClickCount = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Empty,
                    onAddExpenseClick = {},
                    onScanReceiptClick = { scanClickCount++ },
                    onExpenseClick = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.EMPTY_SCAN_RECEIPT_BUTTON).performClick()
        assertEquals(1, scanClickCount)
    }

    @Test
    fun tappingExpenseItem_invokesExpenseClickWithId() {
        var clickedExpenseId: Long? = null
        val expenses = listOf(
            Expense(
                id = 42L,
                amountMinor = 25000L,
                currencyCode = "INR",
                merchant = "Blue Tokai",
                note = null,
                occurredAt = Instant.parse("2026-12-08T07:00:00Z"),
            ),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Content(expenses),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onExpenseClick = { clickedExpenseId = it },
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.expenseItem(42L)).performClick()
        assertEquals(42L, clickedExpenseId)
    }

    @Test
    fun tappingExportAllButton_inContentState_invokesExportAllCallback() {
        var exportAllClickCount = 0
        val expenses = listOf(
            Expense(
                id = 1L,
                amountMinor = 25000L,
                currencyCode = "INR",
                merchant = "Blue Tokai",
                note = null,
                occurredAt = Instant.parse("2026-12-08T07:00:00Z"),
            ),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Content(expenses),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onExpenseClick = {},
                    onExportAllClick = { exportAllClickCount++ },
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EXPORT_ALL_EXPENSES_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.export_all_button)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EXPORT_ALL_EXPENSES_BUTTON).performClick()
        assertEquals(1, exportAllClickCount)
    }

    @Test
    fun categoryFilterChips_displayAndInvokeCallbackOnSelection() {
        val selectedCategories = mutableListOf<String?>()
        val expenses = listOf(
            Expense(
                id = 1L,
                amountMinor = 25000L,
                currencyCode = "INR",
                merchant = "Blue Tokai",
                note = null,
                occurredAt = Instant.parse("2026-12-08T07:00:00Z"),
                category = "Food & Dining",
            ),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Content(
                        expenses = expenses,
                        selectedCategory = "Food & Dining",
                    ),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onExpenseClick = {},
                    onCategorySelected = { selectedCategories.add(it) },
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.CATEGORY_FILTER_ROW).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.CATEGORY_FILTER_ALL_CHIP)
            .assertIsNotSelected()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.categoryFilterChip("Food & Dining"))
            .assertIsSelected()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.categoryFilterChip("Transport"))
            .performScrollTo()
            .assertIsNotSelected()
            .performClick()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.CATEGORY_FILTER_ALL_CHIP)
            .performScrollTo()
            .performClick()

        assertEquals(listOf<String?>("Transport", null), selectedCategories)
    }

    @Test
    fun emptyFilteredContent_showsEmptyFilterMessageWithFilterRowStillVisible() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Content(
                        expenses = emptyList(),
                        selectedCategory = "Health",
                    ),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onExpenseClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.CATEGORY_FILTER_ROW).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EMPTY_FILTERED_EXPENSES).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.empty_filtered_expenses))
            .assertIsDisplayed()
    }

    @Test
    fun searchField_displaysHintAndInvokesCallbackWhenTyping() {
        val queries = mutableListOf<String>()
        val expenses = listOf(
            Expense(
                id = 1L,
                amountMinor = 25000L,
                currencyCode = "INR",
                merchant = "Blue Tokai",
                note = null,
                occurredAt = Instant.parse("2026-12-08T07:00:00Z"),
            ),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState.Content(expenses = expenses),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onExpenseClick = {},
                    onSearchQueryChange = { queries.add(it) },
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EXPENSE_SEARCH_FIELD).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.expense_search_hint))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EXPENSE_SEARCH_FIELD)
            .performTextInput("Tokai")

        assertEquals(listOf("Tokai"), queries)
    }
}
