package com.getdownandcode.snapspend.ui.addexpense

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddExpenseScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun typedInput_isReflectedInFields() {
        composeTestRule.setContent {
            SnapSpendTheme {
                var state by remember { mutableStateOf(AddExpenseUiState()) }
                AddExpenseScreen(
                    uiState = state,
                    onBackClick = {},
                    onAmountChange = { state = state.copy(amountInput = it) },
                    onMerchantChange = { state = state.copy(merchantInput = it) },
                    onNoteChange = { state = state.copy(noteInput = it) },
                    onCurrencyChange = {},
                    onSaveClick = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.AMOUNT_FIELD).performTextInput("125.50")
        composeTestRule.onNodeWithTag(SnapSpendTestTags.MERCHANT_FIELD).performTextInput("Fresh Mart")
        composeTestRule.onNodeWithTag(SnapSpendTestTags.NOTE_FIELD).performTextInput("Vegetables")

        composeTestRule.onNodeWithTag(SnapSpendTestTags.AMOUNT_FIELD).assertTextContains("125.50")
        composeTestRule.onNodeWithTag(SnapSpendTestTags.MERCHANT_FIELD).assertTextContains("Fresh Mart")
        composeTestRule.onNodeWithTag(SnapSpendTestTags.NOTE_FIELD).assertTextContains("Vegetables")
    }

    @Test
    fun blankAndSaveErrors_renderMessages() {
        composeTestRule.setContent {
            SnapSpendTheme {
                AddExpenseScreen(
                    uiState = AddExpenseUiState(
                        amountError = AmountValidationError.BLANK,
                        isMerchantError = true,
                        saveFailed = true,
                    ),
                    onBackClick = {},
                    onAmountChange = {},
                    onMerchantChange = {},
                    onNoteChange = {},
                    onCurrencyChange = {},
                    onSaveClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.error_amount_blank)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.error_merchant_blank)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.ADD_EXPENSE_ERROR).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.error_save_expense)).assertIsDisplayed()
    }

    @Test
    fun invalidAmountError_rendersMessage() {
        composeTestRule.setContent {
            SnapSpendTheme {
                AddExpenseScreen(
                    uiState = AddExpenseUiState(
                        amountInput = "abc",
                        amountError = AmountValidationError.INVALID,
                    ),
                    onBackClick = {},
                    onAmountChange = {},
                    onMerchantChange = {},
                    onNoteChange = {},
                    onCurrencyChange = {},
                    onSaveClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.error_amount_invalid)).assertIsDisplayed()
    }

    @Test
    fun tappingSave_invokesSaveCallback() {
        var saveClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                AddExpenseScreen(
                    uiState = AddExpenseUiState(
                        amountInput = "99.00",
                        merchantInput = "Bakery",
                    ),
                    onBackClick = {},
                    onAmountChange = {},
                    onMerchantChange = {},
                    onNoteChange = {},
                    onCurrencyChange = {},
                    onSaveClick = { saveClicks++ },
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.SAVE_EXPENSE_BUTTON)
            .performScrollTo()
            .performClick()
        assertEquals(1, saveClicks)
    }

    @Test
    fun savingState_disablesSaveButton() {
        var saveClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                AddExpenseScreen(
                    uiState = AddExpenseUiState(
                        amountInput = "99.00",
                        merchantInput = "Bakery",
                        isSaving = true,
                    ),
                    onBackClick = {},
                    onAmountChange = {},
                    onMerchantChange = {},
                    onNoteChange = {},
                    onCurrencyChange = {},
                    onSaveClick = { saveClicks++ },
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.SAVE_EXPENSE_BUTTON)
            .performScrollTo()
            .assertIsNotEnabled()
            .performClick()
        assertEquals(0, saveClicks)
    }

    @Test
    fun expenseDatePresent_displaysReadOnlyDateRow() {
        composeTestRule.setContent {
            SnapSpendTheme {
                AddExpenseScreen(
                    uiState = AddExpenseUiState(
                        amountInput = "120.00",
                        merchantInput = "Blue Tokai",
                        expenseDate = Instant.parse("2026-12-08T10:00:00Z"),
                    ),
                    onBackClick = {},
                    onAmountChange = {},
                    onMerchantChange = {},
                    onNoteChange = {},
                    onCurrencyChange = {},
                    onSaveClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.EXPENSE_DATE_TEXT)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.date_label))
            .assertIsDisplayed()
    }

    @Test
    fun currencyButton_showsCurrentCurrencyCode() {
        composeTestRule.setContent {
            SnapSpendTheme {
                AddExpenseScreen(
                    uiState = AddExpenseUiState(currencyCode = "USD"),
                    onBackClick = {},
                    onAmountChange = {},
                    onMerchantChange = {},
                    onNoteChange = {},
                    onCurrencyChange = {},
                    onSaveClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.CURRENCY_SELECTOR_BUTTON)
            .performScrollTo()
            .assertTextContains(activity.getString(R.string.currency_format, "USD"))
    }

    @Test
    fun tappingCurrencyButton_opensMenu_andSelectingUsdFiresCallback() {
        var selectedCurrency: String? = null

        composeTestRule.setContent {
            SnapSpendTheme {
                AddExpenseScreen(
                    uiState = AddExpenseUiState(),
                    onBackClick = {},
                    onAmountChange = {},
                    onMerchantChange = {},
                    onNoteChange = {},
                    onCurrencyChange = { selectedCurrency = it },
                    onSaveClick = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.CURRENCY_SELECTOR_BUTTON)
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText("USD").performClick()

        assertEquals("USD", selectedCurrency)
    }

    @Test
    fun editMode_showsEditExpenseTitle() {
        composeTestRule.setContent {
            SnapSpendTheme {
                AddExpenseScreen(
                    uiState = AddExpenseUiState(isEditMode = true),
                    onBackClick = {},
                    onAmountChange = {},
                    onMerchantChange = {},
                    onNoteChange = {},
                    onCurrencyChange = {},
                    onSaveClick = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.edit_expense_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.add_expense_title))
            .assertDoesNotExist()
    }

    @Test
    fun tappingCategoryChip_firesCallback_andSelectedChipIsHighlightedAndToggleable() {
        val selectedValues = mutableListOf<String?>()

        composeTestRule.setContent {
            SnapSpendTheme {
                var state by remember { mutableStateOf(AddExpenseUiState()) }
                AddExpenseScreen(
                    uiState = state,
                    onBackClick = {},
                    onAmountChange = {},
                    onMerchantChange = {},
                    onNoteChange = {},
                    onCurrencyChange = {},
                    onSaveClick = {},
                    onCategoryChange = { category ->
                        selectedValues.add(category)
                        state = state.copy(selectedCategory = category)
                    },
                )
            }
        }

        val groceriesChip = SnapSpendTestTags.categoryChip("Groceries")
        composeTestRule.onNodeWithTag(SnapSpendTestTags.ADD_EXPENSE_CATEGORY_ROW)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(groceriesChip)
            .performScrollTo()
            .assertIsNotSelected()
            .performClick()
        composeTestRule.onNodeWithTag(groceriesChip)
            .assertIsSelected()
            .performClick()
        composeTestRule.onNodeWithTag(groceriesChip)
            .assertIsNotSelected()

        assertEquals(listOf<String?>("Groceries", null), selectedValues)
    }
}
