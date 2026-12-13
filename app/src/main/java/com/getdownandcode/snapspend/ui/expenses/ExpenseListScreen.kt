package com.getdownandcode.snapspend.ui.expenses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.export.ReceiptCsvExporter
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.ExpenseCategories
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.components.categoryDisplayLabel
import com.getdownandcode.snapspend.ui.components.rememberFormattedDate
import com.getdownandcode.snapspend.ui.components.shareCsvExport
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.time.Instant
import kotlinx.coroutines.launch

@Composable
fun ExpenseListRoute(
    onAddExpenseClick: () -> Unit,
    onScanReceiptClick: () -> Unit,
    onExpenseClick: (Long) -> Unit,
    viewModel: ExpenseListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val exportChooserTitle = stringResource(R.string.export_all_button)
    ExpenseListScreen(
        uiState = uiState,
        onAddExpenseClick = onAddExpenseClick,
        onScanReceiptClick = onScanReceiptClick,
        onExpenseClick = onExpenseClick,
        onExportAllClick = {
            val expenses = (uiState as? ExpenseListUiState.Content)?.allExpenses.orEmpty()
            coroutineScope.launch {
                shareCsvExport(
                    context = context,
                    fileName = "expenses.csv",
                    chooserTitle = exportChooserTitle,
                    buildCsv = { ReceiptCsvExporter.toCsv(expenses) },
                )
            }
        },
        onCategorySelected = viewModel::onCategoryFilterChange,
        onSearchQueryChange = viewModel::onSearchQueryChange,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseListScreen(
    uiState: ExpenseListUiState,
    onAddExpenseClick: () -> Unit,
    onScanReceiptClick: () -> Unit,
    onExpenseClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onExportAllClick: () -> Unit = {},
    onCategorySelected: (String?) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
                actions = {
                    TextButton(
                        onClick = onExportAllClick,
                        modifier = Modifier.testTag(SnapSpendTestTags.EXPORT_ALL_EXPENSES_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.export_all_button))
                    }
                    TextButton(
                        onClick = onScanReceiptClick,
                        modifier = Modifier.testTag(SnapSpendTestTags.SCAN_RECEIPT_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.scan_receipt_button))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddExpenseClick,
                modifier = Modifier.testTag(SnapSpendTestTags.ADD_EXPENSE_FAB),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.add_expense_fab_cd),
                )
            }
        },
    ) { innerPadding ->
        when (uiState) {
            ExpenseListUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            ExpenseListUiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 24.dp)
                        .testTag(SnapSpendTestTags.EMPTY_STATE),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.empty_expenses_title),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.empty_expenses_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(
                            onClick = onScanReceiptClick,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .testTag(SnapSpendTestTags.EMPTY_SCAN_RECEIPT_BUTTON),
                        ) {
                            Text(text = stringResource(R.string.scan_receipt_button))
                        }
                    }
                }
            }

            is ExpenseListUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        label = { Text(text = stringResource(R.string.expense_search_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, top = 8.dp, end = 16.dp)
                            .testTag(SnapSpendTestTags.EXPENSE_SEARCH_FIELD),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag(SnapSpendTestTags.CATEGORY_FILTER_ROW),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = uiState.selectedCategory == null,
                            onClick = { onCategorySelected(null) },
                            label = { Text(text = stringResource(R.string.category_filter_all)) },
                            modifier = Modifier.testTag(SnapSpendTestTags.CATEGORY_FILTER_ALL_CHIP),
                        )
                        ExpenseCategories.all.forEach { category ->
                            FilterChip(
                                selected = uiState.selectedCategory == category,
                                onClick = { onCategorySelected(category) },
                                label = { Text(text = categoryDisplayLabel(category)) },
                                modifier = Modifier.testTag(SnapSpendTestTags.categoryFilterChip(category)),
                            )
                        }
                    }

                    if (uiState.expenses.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp)
                                .testTag(SnapSpendTestTags.EMPTY_FILTERED_EXPENSES),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.empty_filtered_expenses),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(SnapSpendTestTags.EXPENSE_LIST),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 8.dp,
                                end = 16.dp,
                                bottom = 88.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = uiState.expenses,
                                key = { it.id },
                            ) { expense ->
                                ExpenseRow(
                                    expense = expense,
                                    onClick = { onExpenseClick(expense.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseRow(
    expense: Expense,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formattedAmount = remember(expense.amountMinor, expense.currencyCode) {
        MoneyFormatter.formatAmount(
            minorUnits = expense.amountMinor,
            currencyCode = expense.currencyCode,
        )
    }
    val formattedDate = rememberFormattedDate(expense.occurredAt)

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(SnapSpendTestTags.expenseItem(expense.id)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = expense.merchant,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!expense.note.isNullOrBlank()) {
                    Text(
                        text = expense.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = stringResource(
                    R.string.expense_amount_format,
                    expense.currencyCode,
                    formattedAmount,
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ExpenseListEmptyPreview() {
    SnapSpendTheme {
        ExpenseListScreen(
            uiState = ExpenseListUiState.Empty,
            onAddExpenseClick = {},
            onScanReceiptClick = {},
            onExpenseClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ExpenseListContentPreview() {
    SnapSpendTheme {
        ExpenseListScreen(
            uiState = ExpenseListUiState.Content(
                expenses = listOf(
                    Expense(
                        id = 1L,
                        amountMinor = 123450L,
                        currencyCode = "INR",
                        merchant = "Fresh Mart",
                        note = "Weekly groceries and vegetables",
                        occurredAt = Instant.parse("2026-12-08T07:00:00Z"),
                    ),
                ),
            ),
            onAddExpenseClick = {},
            onScanReceiptClick = {},
            onExpenseClick = {},
        )
    }
}
