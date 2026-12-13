package com.getdownandcode.snapspend.ui.addexpense

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.model.ExpenseCategories
import com.getdownandcode.snapspend.domain.money.SupportedCurrencies
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.components.categoryDisplayLabel
import com.getdownandcode.snapspend.ui.components.rememberFormattedDate
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme

@Composable
fun AddExpenseRoute(
    onNavigateBack: () -> Unit,
    onSaved: () -> Unit,
    editExpenseId: Long? = null,
    viewModel: AddExpenseViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(editExpenseId) {
        if (editExpenseId != null) {
            viewModel.onEditExpenseStarted(editExpenseId)
        } else {
            viewModel.consumePendingReceipt()
        }
    }

    LaunchedEffect(uiState.navigateBack) {
        if (uiState.navigateBack) {
            viewModel.onNavigationHandled()
            onSaved()
        }
    }

    AddExpenseScreen(
        uiState = uiState,
        onBackClick = onNavigateBack,
        onAmountChange = viewModel::onAmountChange,
        onMerchantChange = viewModel::onMerchantChange,
        onNoteChange = viewModel::onNoteChange,
        onCurrencyChange = viewModel::onCurrencyChange,
        onSaveClick = viewModel::onSaveClick,
        onCategoryChange = viewModel::onCategoryChange,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseScreen(
    uiState: AddExpenseUiState,
    onBackClick: () -> Unit,
    onAmountChange: (String) -> Unit,
    onMerchantChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCategoryChange: (String?) -> Unit = {},
) {
    var currencyMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (uiState.isEditMode) {
                                R.string.edit_expense_title
                            } else {
                                R.string.add_expense_title
                            },
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back_cd),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = uiState.amountInput,
                onValueChange = onAmountChange,
                label = { Text(text = stringResource(R.string.amount_label)) },
                suffix = { Text(text = uiState.currencyCode) },
                singleLine = true,
                enabled = !uiState.isSaving,
                isError = uiState.amountError != null,
                supportingText = uiState.amountError?.let { error ->
                    {
                        val messageRes = when (error) {
                            AmountValidationError.BLANK -> R.string.error_amount_blank
                            AmountValidationError.INVALID -> R.string.error_amount_invalid
                        }
                        Text(text = stringResource(messageRes))
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(SnapSpendTestTags.AMOUNT_FIELD),
            )

            Box {
                OutlinedButton(
                    onClick = { currencyMenuExpanded = true },
                    enabled = !uiState.isSaving,
                    modifier = Modifier.testTag(SnapSpendTestTags.CURRENCY_SELECTOR_BUTTON),
                ) {
                    Text(
                        text = stringResource(R.string.currency_format, uiState.currencyCode),
                    )
                }
                DropdownMenu(
                    expanded = currencyMenuExpanded,
                    onDismissRequest = { currencyMenuExpanded = false },
                ) {
                    SupportedCurrencies.codes.forEach { code ->
                        DropdownMenuItem(
                            text = { Text(text = code) },
                            onClick = {
                                onCurrencyChange(code)
                                currencyMenuExpanded = false
                            },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.merchantInput,
                onValueChange = onMerchantChange,
                label = { Text(text = stringResource(R.string.merchant_label)) },
                singleLine = true,
                enabled = !uiState.isSaving,
                isError = uiState.isMerchantError,
                supportingText = if (uiState.isMerchantError) {
                    { Text(text = stringResource(R.string.error_merchant_blank)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(SnapSpendTestTags.MERCHANT_FIELD),
            )

            OutlinedTextField(
                value = uiState.noteInput,
                onValueChange = onNoteChange,
                label = { Text(text = stringResource(R.string.note_label)) },
                singleLine = false,
                minLines = 3,
                maxLines = 5,
                enabled = !uiState.isSaving,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(SnapSpendTestTags.NOTE_FIELD),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.category_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag(SnapSpendTestTags.ADD_EXPENSE_CATEGORY_ROW),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpenseCategories.all.forEach { category ->
                        val selected = uiState.selectedCategory == category
                        FilterChip(
                            selected = selected,
                            onClick = { onCategoryChange(if (selected) null else category) },
                            label = { Text(text = categoryDisplayLabel(category)) },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.testTag(SnapSpendTestTags.categoryChip(category)),
                        )
                    }
                }
            }

            uiState.expenseDate?.let { expenseDate ->
                val formattedDate = rememberFormattedDate(expenseDate)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(SnapSpendTestTags.EXPENSE_DATE_TEXT),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.date_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (uiState.saveFailed) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(SnapSpendTestTags.ADD_EXPENSE_ERROR),
                ) {
                    Text(
                        text = stringResource(R.string.error_save_expense),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            Button(
                onClick = onSaveClick,
                enabled = !uiState.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(SnapSpendTestTags.SAVE_EXPENSE_BUTTON),
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(text = stringResource(R.string.save_expense_button))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AddExpenseScreenPreview() {
    SnapSpendTheme {
        AddExpenseScreen(
            uiState = AddExpenseUiState(
                amountInput = "250.00",
                merchantInput = "Blue Tokai",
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
