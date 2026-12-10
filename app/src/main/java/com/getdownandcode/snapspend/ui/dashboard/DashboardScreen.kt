package com.getdownandcode.snapspend.ui.dashboard

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.dashboard.CurrencyTotal
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.expenses.ExpenseRow
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.time.Instant

@Composable
fun DashboardRoute(
    onAddExpenseClick: () -> Unit,
    onScanReceiptClick: () -> Unit,
    onUploadImageClick: () -> Unit,
    onViewAllExpensesClick: () -> Unit,
    onExpenseClick: (Long) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    DashboardScreen(
        uiState = uiState,
        onAddExpenseClick = onAddExpenseClick,
        onScanReceiptClick = onScanReceiptClick,
        onUploadImageClick = onUploadImageClick,
        onViewAllExpensesClick = onViewAllExpensesClick,
        onExpenseClick = onExpenseClick,
        onCurrencySelected = viewModel::onCurrencySelected,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onAddExpenseClick: () -> Unit,
    onScanReceiptClick: () -> Unit,
    onUploadImageClick: () -> Unit,
    onViewAllExpensesClick: () -> Unit,
    onExpenseClick: (Long) -> Unit,
    onCurrencySelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(title = { Text(text = stringResource(R.string.dashboard_title)) })
        },
    ) { innerPadding ->
        when (uiState) {
            DashboardUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            DashboardUiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 24.dp),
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
                            text = stringResource(R.string.dashboard_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onAddExpenseClick,
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            Text(text = stringResource(R.string.add_expense_title))
                        }
                        OutlinedButton(onClick = onScanReceiptClick) {
                            Text(text = stringResource(R.string.scan_receipt_button))
                        }
                        OutlinedButton(
                            onClick = onUploadImageClick,
                            modifier = Modifier.testTag(SnapSpendTestTags.DASHBOARD_UPLOAD_BUTTON),
                        ) {
                            Text(text = stringResource(R.string.upload_image_button))
                        }
                    }
                }
            }

            is DashboardUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                        .testTag(SnapSpendTestTags.DASHBOARD_SCREEN),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (uiState.showCurrencySelector) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .testTag(SnapSpendTestTags.CURRENCY_SELECTOR),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.totals.forEach { total ->
                                FilterChip(
                                    selected = total.currencyCode == uiState.selectedCurrencyCode,
                                    onClick = { onCurrencySelected(total.currencyCode) },
                                    label = { Text(text = total.currencyCode) },
                                    modifier = Modifier.testTag(
                                        SnapSpendTestTags.currencyChip(total.currencyCode),
                                    ),
                                )
                            }
                        }
                    }

                    uiState.selectedTotal?.let { selectedTotal ->
                        CurrencySummaryCard(total = selectedTotal)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onAddExpenseClick,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.add_expense_title))
                        }
                        OutlinedButton(
                            onClick = onScanReceiptClick,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.scan_receipt_button))
                        }
                    }

                    OutlinedButton(
                        onClick = onUploadImageClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.DASHBOARD_UPLOAD_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.upload_image_button))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.recent_expenses_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(
                            onClick = onViewAllExpensesClick,
                            modifier = Modifier.testTag(
                                SnapSpendTestTags.VIEW_ALL_EXPENSES_BUTTON,
                            ),
                        ) {
                            Text(text = stringResource(R.string.view_all_expenses_button))
                        }
                    }

                    uiState.recentExpenses.forEach { expense ->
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

@Composable
private fun CurrencySummaryCard(
    total: CurrencyTotal,
    modifier: Modifier = Modifier,
) {
    val formattedAllTime = remember(total.currencyCode, total.allTimeMinor) {
        MoneyFormatter.formatAmount(
            minorUnits = total.allTimeMinor,
            currencyCode = total.currencyCode,
        )
    }
    val formattedThisMonth = remember(total.currencyCode, total.thisMonthMinor) {
        MoneyFormatter.formatAmount(
            minorUnits = total.thisMonthMinor,
            currencyCode = total.currencyCode,
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.total_all_time_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = stringResource(
                        R.string.expense_amount_format,
                        total.currencyCode,
                        formattedAllTime,
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.total_this_month_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = stringResource(
                        R.string.expense_amount_format,
                        total.currencyCode,
                        formattedThisMonth,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardEmptyPreview() {
    SnapSpendTheme {
        DashboardScreen(
            uiState = DashboardUiState.Empty,
            onAddExpenseClick = {},
            onScanReceiptClick = {},
            onUploadImageClick = {},
            onViewAllExpensesClick = {},
            onExpenseClick = {},
            onCurrencySelected = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardContentPreview() {
    SnapSpendTheme {
        DashboardScreen(
            uiState = DashboardUiState.Content(
                totals = listOf(
                    CurrencyTotal(
                        currencyCode = "INR",
                        allTimeMinor = 123450L,
                        thisMonthMinor = 50000L,
                        expenseCount = 3,
                    ),
                ),
                selectedCurrencyCode = "INR",
                showCurrencySelector = false,
                recentExpenses = listOf(
                    Expense(
                        id = 1L,
                        amountMinor = 50000L,
                        currencyCode = "INR",
                        merchant = "Fresh Mart",
                        note = "Weekly groceries",
                        occurredAt = Instant.parse("2026-12-08T07:00:00Z"),
                    ),
                ),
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
