package com.getdownandcode.snapspend.ui.expensedetails

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun ExpenseDetailsRoute(
    onNavigateBack: () -> Unit,
    onEditClick: (Long) -> Unit,
    onDeleted: () -> Unit,
    viewModel: ExpenseDetailsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val deleted = (uiState as? ExpenseDetailsUiState.Content)?.deleted == true

    LaunchedEffect(deleted) {
        if (deleted) {
            onDeleted()
        }
    }

    ExpenseDetailsScreen(
        uiState = uiState,
        onBackClick = onNavigateBack,
        onEditClick = onEditClick,
        onDeleteClick = viewModel::deleteExpense,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailsScreen(
    uiState: ExpenseDetailsUiState,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    onEditClick: (Long) -> Unit = {},
    onDeleteClick: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.expense_details_title)) },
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
        when (uiState) {
            ExpenseDetailsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            ExpenseDetailsUiState.NotFound -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.expense_not_found),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            is ExpenseDetailsUiState.Content -> {
                val expense = uiState.expense
                val receipt = expense.receipt
                var showDeleteDialog by remember { mutableStateOf(false) }
                val locale = LocalLocale.current.platformLocale
                val zoneId = ZoneId.systemDefault()
                val dateFormatter = remember(locale, zoneId) {
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                        .withLocale(locale)
                        .withZone(zoneId)
                }
                val formattedExpenseAmount = remember(expense.amountMinor, expense.currencyCode) {
                    MoneyFormatter.formatAmount(
                        minorUnits = expense.amountMinor,
                        currencyCode = expense.currencyCode,
                    )
                }
                val formattedExpenseDate = remember(expense.occurredAt, dateFormatter) {
                    dateFormatter.format(expense.occurredAt)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                        .testTag(SnapSpendTestTags.EXPENSE_DETAILS_SCREEN),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = expense.merchant,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = stringResource(
                                    R.string.expense_amount_format,
                                    expense.currencyCode,
                                    formattedExpenseAmount,
                                ),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = formattedExpenseDate,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Button(
                        onClick = { onEditClick(expense.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.EDIT_EXPENSE_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.edit_expense_title))
                    }

                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.DELETE_EXPENSE_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.delete_expense_button))
                    }

                    if (!expense.note.isNullOrBlank()) {
                        DetailSectionCard(title = stringResource(R.string.note_label)) {
                            Text(
                                text = expense.note,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    if (receipt != null) {
                        if (receipt.items.isNotEmpty()) {
                            DetailSectionCard(title = stringResource(R.string.items_title)) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(SnapSpendTestTags.RECEIPT_ITEMS_LIST),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    receipt.items.forEachIndexed { index, item ->
                                        val formattedItemAmount = remember(
                                            item.amountMinor,
                                            receipt.currencyCode,
                                        ) {
                                            MoneyFormatter.formatAmount(
                                                minorUnits = item.amountMinor,
                                                currencyCode = receipt.currencyCode,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            val qtyText = item.quantity
                                                ?.takeIf { it > 1 }
                                                ?.let { stringResource(R.string.quantity_format, it) }
                                            Text(
                                                text = if (qtyText != null) {
                                                    "${item.name} $qtyText"
                                                } else {
                                                    item.name
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.expense_amount_format,
                                                    receipt.currencyCode,
                                                    formattedItemAmount,
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                        if (index < receipt.items.lastIndex) {
                                            HorizontalDivider()
                                        }
                                    }
                                }
                            }
                        }

                        if (receipt.subtotalAmountMinor != null ||
                            receipt.discountAmountMinor != null ||
                            receipt.taxAmountMinor != null ||
                            receipt.tipAmountMinor != null ||
                            receipt.roundOffMinor != null ||
                            receipt.totalAmountMinor != null
                        ) {
                            DetailSectionCard(title = stringResource(R.string.summary_title)) {
                                receipt.subtotalAmountMinor?.let { subtotal ->
                                    AmountDetailRow(
                                        label = stringResource(R.string.subtotal_label),
                                        amountMinor = subtotal,
                                        currencyCode = receipt.currencyCode,
                                    )
                                }
                                receipt.discountAmountMinor?.let { discount ->
                                    AmountDetailRow(
                                        label = stringResource(R.string.discount_label),
                                        amountMinor = discount,
                                        currencyCode = receipt.currencyCode,
                                    )
                                }
                                receipt.taxAmountMinor?.let { tax ->
                                    AmountDetailRow(
                                        label = stringResource(R.string.tax_label),
                                        amountMinor = tax,
                                        currencyCode = receipt.currencyCode,
                                    )
                                }
                                receipt.tipAmountMinor?.let { tip ->
                                    AmountDetailRow(
                                        label = stringResource(R.string.tip_label),
                                        amountMinor = tip,
                                        currencyCode = receipt.currencyCode,
                                    )
                                }
                                receipt.roundOffMinor?.let { roundOff ->
                                    AmountDetailRow(
                                        label = stringResource(R.string.round_off_label),
                                        amountMinor = roundOff,
                                        currencyCode = receipt.currencyCode,
                                    )
                                }
                                receipt.totalAmountMinor?.let { total ->
                                    AmountDetailRow(
                                        label = stringResource(R.string.total_label),
                                        amountMinor = total,
                                        currencyCode = receipt.currencyCode,
                                    )
                                }
                            }
                        }

                        if (receipt.transactionId != null ||
                            receipt.receiptNumber != null ||
                            receipt.paymentMethod != null ||
                            receipt.occurredAt != null
                        ) {
                            DetailSectionCard(title = stringResource(R.string.details_title)) {
                                receipt.transactionId?.let { txnId ->
                                    LabelValueRow(
                                        label = stringResource(R.string.transaction_id_label),
                                        value = txnId,
                                    )
                                }
                                receipt.receiptNumber?.let { receiptNo ->
                                    LabelValueRow(
                                        label = stringResource(R.string.receipt_number_label),
                                        value = receiptNo,
                                    )
                                }
                                receipt.paymentMethod?.let { payment ->
                                    LabelValueRow(
                                        label = stringResource(R.string.payment_method_label),
                                        value = payment,
                                    )
                                }
                                receipt.occurredAt?.let { receiptDate ->
                                    val formattedReceiptDate = remember(receiptDate, dateFormatter) {
                                        dateFormatter.format(receiptDate)
                                    }
                                    LabelValueRow(
                                        label = stringResource(R.string.date_label),
                                        value = formattedReceiptDate,
                                    )
                                }
                            }
                        }

                        if (receipt.rawText.isNotBlank()) {
                            DetailSectionCard(title = stringResource(R.string.raw_text_title)) {
                                SelectionContainer {
                                    Text(
                                        text = receipt.rawText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag(SnapSpendTestTags.RECEIPT_RAW_TEXT),
                                    )
                                }
                            }
                        }
                    }
                }

                if (showDeleteDialog) {
                    AlertDialog(
                        onDismissRequest = { showDeleteDialog = false },
                        title = { Text(text = stringResource(R.string.delete_expense_confirm_title)) },
                        text = { Text(text = stringResource(R.string.delete_expense_confirm_body)) },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showDeleteDialog = false
                                    onDeleteClick()
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.delete_expense_button),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteDialog = false }) {
                                Text(text = stringResource(R.string.cancel_button))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            content()
        }
    }
}

@Composable
private fun AmountDetailRow(
    label: String,
    amountMinor: Long,
    currencyCode: String,
) {
    val formatted = remember(amountMinor, currencyCode) {
        MoneyFormatter.formatAmount(
            minorUnits = amountMinor,
            currencyCode = currencyCode,
        )
    }
    LabelValueRow(
        label = label,
        value = stringResource(R.string.expense_amount_format, currencyCode, formatted),
    )
}

@Composable
private fun LabelValueRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ExpenseDetailsReceiptPreview() {
    val raw = "Blue Tokai Coffee\nPour Over x2 360.00\nSub Total 360.00\nTax 18.00\nTotal 378.00"
    SnapSpendTheme {
        ExpenseDetailsScreen(
            uiState = ExpenseDetailsUiState.Content(
                Expense(
                    id = 1L,
                    amountMinor = 37800L,
                    currencyCode = "INR",
                    merchant = "Blue Tokai Coffee",
                    note = "Client meeting",
                    occurredAt = Instant.parse("2026-12-08T10:00:00Z"),
                    receipt = ReceiptDetails(
                        merchant = "Blue Tokai Coffee",
                        totalAmountMinor = 37800L,
                        subtotalAmountMinor = 36000L,
                        taxAmountMinor = 1800L,
                        tipAmountMinor = null,
                        transactionId = "TXN-88412",
                        receiptNumber = "ORD-502",
                        paymentMethod = "UPI",
                        occurredAt = Instant.parse("2026-12-08T10:00:00Z"),
                        currencyCode = "INR",
                        items = listOf(
                            ReceiptLineItem(
                                name = "Pour Over",
                                quantity = 2,
                                amountMinor = 36000L,
                            ),
                        ),
                        rawText = raw,
                    ),
                ),
            ),
            onBackClick = {},
        )
    }
}
