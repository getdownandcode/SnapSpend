package com.getdownandcode.snapspend.ui.dashboard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.dashboard.CurrencyTotal
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun emptyState_showsTextsAndWiresAddAndScanActions() {
        var addClicks = 0
        var scanClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Empty,
                    onAddExpenseClick = { addClicks++ },
                    onScanReceiptClick = { scanClicks++ },
                    onUploadImageClick = {},
                    onViewAllExpensesClick = {},
                    onExpenseClick = {},
                    onCurrencySelected = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.empty_expenses_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.dashboard_empty_body))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.add_expense_title))
            .performClick()
        composeTestRule.onNodeWithText(activity.getString(R.string.scan_receipt_button))
            .performClick()

        assertEquals(1, addClicks)
        assertEquals(1, scanClicks)
    }

    @Test
    fun singleCurrencyContent_showsFormattedTotalAndHidesSelector() {
        composeTestRule.setContent {
            SnapSpendTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        totals = listOf(
                            CurrencyTotal(
                                currencyCode = "INR",
                                allTimeMinor = 123_450L,
                                thisMonthMinor = 50_000L,
                                expenseCount = 3,
                            ),
                        ),
                        selectedCurrencyCode = "INR",
                        showCurrencySelector = false,
                        recentExpenses = emptyList(),
                    ),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onUploadImageClick = {},
                    onViewAllExpensesClick = {},
                    onExpenseClick = {},
                    onCurrencySelected = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.DASHBOARD_SCREEN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.CURRENCY_SELECTOR).assertDoesNotExist()
        composeTestRule.onNodeWithText(
            activity.getString(R.string.expense_amount_format, "INR", "1,234.50"),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            activity.getString(R.string.expense_amount_format, "INR", "500.00"),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("INR").assertDoesNotExist()
        composeTestRule.onNodeWithText("3 expenses").assertDoesNotExist()
    }

    @Test
    fun multiCurrencyContent_showsChipsAndTappingUsdFiresCallback() {
        var selectedCurrency: String? = null

        composeTestRule.setContent {
            SnapSpendTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        totals = listOf(
                            CurrencyTotal("INR", 10_000L, 10_000L, 1),
                            CurrencyTotal("USD", 2_500L, 2_500L, 1),
                        ),
                        selectedCurrencyCode = "INR",
                        showCurrencySelector = true,
                        recentExpenses = emptyList(),
                    ),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onUploadImageClick = {},
                    onViewAllExpensesClick = {},
                    onExpenseClick = {},
                    onCurrencySelected = { selectedCurrency = it },
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.CURRENCY_SELECTOR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.currencyChip("INR")).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.currencyChip("USD")).performClick()

        assertEquals("USD", selectedCurrency)
    }

    @Test
    fun recentExpenseRow_tapFiresExpenseClick() {
        var clickedExpenseId: Long? = null
        val recentExpense = Expense(
            id = 42L,
            amountMinor = 25_000L,
            currencyCode = "INR",
            merchant = "Blue Tokai",
            note = null,
            occurredAt = Instant.parse("2026-12-08T07:00:00Z"),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        totals = listOf(CurrencyTotal("INR", 25_000L, 25_000L, 1)),
                        selectedCurrencyCode = "INR",
                        showCurrencySelector = false,
                        recentExpenses = listOf(recentExpense),
                    ),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onUploadImageClick = {},
                    onViewAllExpensesClick = {},
                    onExpenseClick = { clickedExpenseId = it },
                    onCurrencySelected = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.expenseItem(42L))
            .performScrollTo()
            .performClick()

        assertEquals(42L, clickedExpenseId)
    }

    @Test
    fun viewAllButton_firesCallback() {
        var viewAllClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        totals = listOf(CurrencyTotal("INR", 25_000L, 25_000L, 1)),
                        selectedCurrencyCode = "INR",
                        showCurrencySelector = false,
                        recentExpenses = emptyList(),
                    ),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onUploadImageClick = {},
                    onViewAllExpensesClick = { viewAllClicks++ },
                    onExpenseClick = {},
                    onCurrencySelected = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.VIEW_ALL_EXPENSES_BUTTON)
            .performScrollTo()
            .performClick()

        assertEquals(1, viewAllClicks)
    }

    @Test
    fun contentState_showsUploadButtonAndFiresCallback() {
        var uploadClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        totals = listOf(CurrencyTotal("INR", 25_000L, 25_000L, 1)),
                        selectedCurrencyCode = "INR",
                        showCurrencySelector = false,
                        recentExpenses = emptyList(),
                    ),
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onUploadImageClick = { uploadClicks++ },
                    onViewAllExpensesClick = {},
                    onExpenseClick = {},
                    onCurrencySelected = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.DASHBOARD_UPLOAD_BUTTON)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.upload_image_button))
            .performClick()

        assertEquals(1, uploadClicks)
    }

    @Test
    fun emptyState_showsUploadButtonAndFiresCallback() {
        var uploadClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Empty,
                    onAddExpenseClick = {},
                    onScanReceiptClick = {},
                    onUploadImageClick = { uploadClicks++ },
                    onViewAllExpensesClick = {},
                    onExpenseClick = {},
                    onCurrencySelected = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.DASHBOARD_UPLOAD_BUTTON)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.upload_image_button))
            .performClick()

        assertEquals(1, uploadClicks)
    }
}
