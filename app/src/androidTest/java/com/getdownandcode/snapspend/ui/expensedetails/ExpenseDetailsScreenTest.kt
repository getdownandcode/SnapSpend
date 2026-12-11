package com.getdownandcode.snapspend.ui.expensedetails

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        composeTestRule.onNodeWithText(activity.getString(R.string.discount_label))
            .assertDoesNotExist()
        composeTestRule.onNodeWithText(activity.getString(R.string.round_off_label))
            .assertDoesNotExist()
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

    @Test
    fun receiptSummary_showsDiscountAndRoundOffInOrderWithSignedFormatting() {
        val expense = Expense(
            id = 3L,
            amountMinor = 21500L,
            currencyCode = "INR",
            merchant = "Donebiryani Mane",
            note = null,
            occurredAt = Instant.parse("2026-12-10T06:52:00Z"),
            receipt = ReceiptDetails(
                merchant = "Donebiryani Mane",
                totalAmountMinor = 21500L,
                subtotalAmountMinor = 30000L,
                taxAmountMinor = 1026L,
                tipAmountMinor = 500L,
                transactionId = null,
                receiptNumber = "23412",
                paymentMethod = "Online",
                occurredAt = Instant.parse("2026-12-10T06:52:00Z"),
                currencyCode = "INR",
                items = listOf(
                    ReceiptLineItem(
                        name = "Butter Pepper Chicken",
                        quantity = 1,
                        amountMinor = 30000L,
                    ),
                ),
                rawText = "Donebiryani Mane",
                discountAmountMinor = -9500L,
                roundOffMinor = -26L,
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
        val subtotalNode = composeTestRule.onNodeWithText(activity.getString(R.string.subtotal_label))
            .performScrollTo()
            .assertIsDisplayed()
        val discountNode = composeTestRule.onNodeWithText(activity.getString(R.string.discount_label))
            .performScrollTo()
            .assertIsDisplayed()
        val taxNode = composeTestRule.onNodeWithText(activity.getString(R.string.tax_label))
            .performScrollTo()
            .assertIsDisplayed()
        val tipNode = composeTestRule.onNodeWithText(activity.getString(R.string.tip_label))
            .performScrollTo()
            .assertIsDisplayed()
        val roundOffNode = composeTestRule.onNodeWithText(activity.getString(R.string.round_off_label))
            .performScrollTo()
            .assertIsDisplayed()
        val totalNode = composeTestRule.onNodeWithText(activity.getString(R.string.total_label))
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithText(
            activity.getString(R.string.expense_amount_format, "INR", "-95.00"),
        ).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(
            activity.getString(R.string.expense_amount_format, "INR", "-0.26"),
        ).performScrollTo().assertIsDisplayed()

        val tops = listOf(subtotalNode, discountNode, taxNode, tipNode, roundOffNode, totalNode)
            .map { it.fetchSemanticsNode().boundsInRoot.top }
        assertTrue("Expected summary rows in ascending vertical order: $tops", tops.zipWithNext().all { (a, b) -> a < b })
    }

    @Test
    fun editButton_firesCallbackWithExpenseId() {
        var editedId: Long? = null
        val expense = Expense(
            id = 42L,
            amountMinor = 21500L,
            currencyCode = "INR",
            merchant = "Donebiryani Mane",
            note = null,
            occurredAt = Instant.parse("2026-12-10T06:52:00Z"),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseDetailsScreen(
                    uiState = ExpenseDetailsUiState.Content(expense),
                    onBackClick = {},
                    onEditClick = { editedId = it },
                    onDeleteClick = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.EDIT_EXPENSE_BUTTON)
            .performScrollTo()
            .performClick()

        assertEquals(42L, editedId)
    }

    @Test
    fun deleteButton_opensConfirmationDialog_andConfirmFiresDeleteCallback() {
        var deleteClicks = 0
        val expense = Expense(
            id = 42L,
            amountMinor = 21500L,
            currencyCode = "INR",
            merchant = "Donebiryani Mane",
            note = null,
            occurredAt = Instant.parse("2026-12-10T06:52:00Z"),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseDetailsScreen(
                    uiState = ExpenseDetailsUiState.Content(expense),
                    onBackClick = {},
                    onEditClick = {},
                    onDeleteClick = { deleteClicks++ },
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.DELETE_EXPENSE_BUTTON)
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithText(activity.getString(R.string.delete_expense_confirm_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.delete_expense_confirm_body))
            .assertIsDisplayed()

        composeTestRule.onNode(
            hasText(activity.getString(R.string.delete_expense_button)) and hasAnyAncestor(isDialog()),
        ).performClick()

        assertEquals(1, deleteClicks)
        composeTestRule.onNodeWithText(activity.getString(R.string.delete_expense_confirm_title))
            .assertDoesNotExist()
    }

    @Test
    fun deleteDialog_cancelDismissesWithoutFiringDeleteCallback() {
        var deleteClicks = 0
        val expense = Expense(
            id = 42L,
            amountMinor = 21500L,
            currencyCode = "INR",
            merchant = "Donebiryani Mane",
            note = null,
            occurredAt = Instant.parse("2026-12-10T06:52:00Z"),
        )

        composeTestRule.setContent {
            SnapSpendTheme {
                ExpenseDetailsScreen(
                    uiState = ExpenseDetailsUiState.Content(expense),
                    onBackClick = {},
                    onEditClick = {},
                    onDeleteClick = { deleteClicks++ },
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.DELETE_EXPENSE_BUTTON)
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithText(activity.getString(R.string.delete_expense_confirm_title))
            .assertIsDisplayed()

        composeTestRule.onNodeWithText(activity.getString(R.string.cancel_button))
            .performClick()

        assertEquals(0, deleteClicks)
        composeTestRule.onNodeWithText(activity.getString(R.string.delete_expense_confirm_title))
            .assertDoesNotExist()
    }
}
