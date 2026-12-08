package com.getdownandcode.snapspend.ui.expensedetails

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseDetailsScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun receiptExpense_showsMerchantTotalItemsTxnIdAndRawText() {
        val rawText = "Main Street Restaurant\nClub Sandwich x2 16.00\nTotal 19.50"
        val expense = Expense(
            id = 1L,
            amountMinor = 1950L,
            currencyCode = "USD",
            merchant = "Main Street Restaurant",
            note = "Client lunch",
            occurredAt = Instant.parse("2026-12-08T11:36:00Z"),
            receipt = ReceiptDetails(
                merchant = "Main Street Restaurant",
                totalAmountMinor = 1950L,
                subtotalAmountMinor = 1600L,
                taxAmountMinor = 150L,
                tipAmountMinor = 200L,
                transactionId = "TXN-55421",
                receiptNumber = "ORD-901",
                paymentMethod = "Visa",
                occurredAt = Instant.parse("2026-12-08T11:36:00Z"),
                currencyCode = "USD",
                items = listOf(
                    ReceiptLineItem(name = "Club Sandwich", quantity = 2, amountMinor = 1600L),
                ),
                rawText = rawText,
            ),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseDetailsScreen(
                    uiState = ExpenseDetailsUiState.Content(expense),
                    onBackClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EXPENSE_DETAILS_SCREEN).assertIsDisplayed()
        composeTestRule.onNodeWithText("Main Street Restaurant").assertIsDisplayed()
        composeTestRule.onNodeWithText("Client lunch").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_ITEMS_LIST)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "Club Sandwich ${activity.getString(R.string.quantity_format, 2)}",
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("TXN-55421").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_RAW_TEXT)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(rawText).assertIsDisplayed()
    }

    @Test
    fun manualExpense_showsNoteAndHidesItemsAndRawText() {
        val expense = Expense(
            id = 2L,
            amountMinor = 45000L,
            currencyCode = "INR",
            merchant = "Metro Station",
            note = "Monthly pass",
            occurredAt = Instant.parse("2026-12-08T09:00:00Z"),
            receipt = null,
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseDetailsScreen(
                    uiState = ExpenseDetailsUiState.Content(expense),
                    onBackClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EXPENSE_DETAILS_SCREEN).assertIsDisplayed()
        composeTestRule.onNodeWithText("Metro Station").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            activity.getString(R.string.expense_amount_format, "INR", "450.00"),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("Monthly pass").assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_ITEMS_LIST).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_RAW_TEXT).assertDoesNotExist()
        composeTestRule.onNodeWithText(activity.getString(R.string.items_title)).assertDoesNotExist()
    }

    @Test
    fun notFoundState_showsNotFoundMessage() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseDetailsScreen(
                    uiState = ExpenseDetailsUiState.NotFound,
                    onBackClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.expense_not_found))
            .assertIsDisplayed()
    }
}
