package com.getdownandcode.snapspend.ui.expensedetails

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.data.export.ReceiptPdfExporter
import com.getdownandcode.snapspend.domain.export.ReceiptCsvExporter
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.formatQuantityMilli
import com.getdownandcode.snapspend.domain.model.formatRateBasisPoints
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExpenseDetailsRoute(
    onNavigateBack: () -> Unit,
    onEditClick: (Long) -> Unit,
    onDeleted: () -> Unit,
    viewModel: ExpenseDetailsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val deleted = (uiState as? ExpenseDetailsUiState.Content)?.deleted == true
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(deleted) {
        if (deleted) {
            onDeleted()
        }
    }

    fun currentExpense(): Expense? = (uiState as? ExpenseDetailsUiState.Content)?.expense

    ExpenseDetailsScreen(
        uiState = uiState,
        onBackClick = onNavigateBack,
        onEditClick = onEditClick,
        onDeleteClick = viewModel::deleteExpense,
        onExportCsvClick = {
            val expense = currentExpense() ?: return@ExpenseDetailsScreen
            coroutineScope.launch {
                val file = withContext(Dispatchers.IO) { writeCsvExportFile(context, expense) }
                // Wildcard type so document-capable targets such as WhatsApp appear
                // in the system share sheet for files, not just mail/drive apps.
                shareExportFile(context, file, "*/*")
            }
        },
        onExportPdfClick = {
            val expense = currentExpense() ?: return@ExpenseDetailsScreen
            coroutineScope.launch {
                val file = withContext(Dispatchers.IO) {
                    ReceiptPdfExporter.writeToCache(context, expense)
                }
                shareExportFile(context, file, "*/*")
            }
        },
        onShareWhatsAppCsvClick = {
            val expense = currentExpense() ?: return@ExpenseDetailsScreen
            coroutineScope.launch {
                val shared = withContext(Dispatchers.IO) {
                    shareCsvToWhatsApp(context, expense)
                }
                if (!shared) {
                    Toast.makeText(context, R.string.whatsapp_not_installed, Toast.LENGTH_LONG).show()
                }
            }
        },
        onSaveCsvDownloadsClick = {
            val expense = currentExpense() ?: return@ExpenseDetailsScreen
            coroutineScope.launch {
                val result = withContext(Dispatchers.IO) {
                    saveCsvToDownloads(context, expense)
                }
                val messageRes = when (result) {
                    CsvDownloadsResult.SAVED -> R.string.csv_saved_message
                    CsvDownloadsResult.UNSUPPORTED -> R.string.downloads_unsupported_message
                    CsvDownloadsResult.FAILED -> R.string.csv_save_failed_message
                }
                Toast.makeText(context, messageRes, Toast.LENGTH_LONG).show()
            }
        },
        onCopyCsvClick = {
            val expense = currentExpense() ?: return@ExpenseDetailsScreen
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(
                ClipData.newPlainText("SnapSpend receipt CSV", ReceiptCsvExporter.toCsv(expense)),
            )
            Toast.makeText(context, R.string.csv_copied_message, Toast.LENGTH_LONG).show()
        },
    )
}

private fun shareExportFile(context: Context, file: File, mimeType: String) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(sendIntent, context.getString(R.string.export_receipt_button))
    context.startActivity(chooser)
}

private fun writeCsvExportFile(context: Context, expense: Expense): File {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    return File(dir, "receipt-${expense.id}.csv").apply {
        writeText(ReceiptCsvExporter.toCsv(expense))
    }
}

/** Sends the CSV straight to WhatsApp as a document; false when WhatsApp is absent. */
private fun shareCsvToWhatsApp(context: Context, expense: Expense): Boolean {
    val file = writeCsvExportFile(context, expense)
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
    val targetPackage = packages.firstOrNull { pkg ->
        try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    } ?: return false

    val intent = Intent(Intent.ACTION_SEND).apply {
        setPackage(targetPackage)
        type = "*/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(intent)
    return true
}

private enum class CsvDownloadsResult { SAVED, UNSUPPORTED, FAILED }

/** Saves the CSV into the shared Downloads collection so other apps (AI chats) can attach it. */
private fun saveCsvToDownloads(context: Context, expense: Expense): CsvDownloadsResult {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return CsvDownloadsResult.UNSUPPORTED
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, "receipt-${expense.id}.csv")
        put(MediaStore.Downloads.MIME_TYPE, "text/csv")
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
    }
    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: return CsvDownloadsResult.FAILED
    val written = resolver.openOutputStream(uri)?.use { output ->
        output.write(ReceiptCsvExporter.toCsv(expense).toByteArray(Charsets.UTF_8))
        true
    } ?: false
    return if (written) CsvDownloadsResult.SAVED else CsvDownloadsResult.FAILED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailsScreen(
    uiState: ExpenseDetailsUiState,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    onEditClick: (Long) -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onExportCsvClick: () -> Unit = {},
    onExportPdfClick: () -> Unit = {},
    onCopyCsvClick: () -> Unit = {},
    onShareWhatsAppCsvClick: () -> Unit = {},
    onSaveCsvDownloadsClick: () -> Unit = {},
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
                var showExportDialog by remember { mutableStateOf(false) }
                var showScannedText by rememberSaveable(expense.id) { mutableStateOf(false) }
                val locale = LocalLocale.current.platformLocale
                val zoneId = ZoneId.systemDefault()
                val dateFormatter = remember(locale, zoneId) {
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                        .withLocale(locale)
                        .withZone(zoneId)
                }
                val dateTimeFormatter = remember(locale, zoneId) {
                    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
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

                    if (receipt != null) {
                        OutlinedButton(
                            onClick = { showExportDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(SnapSpendTestTags.EXPORT_RECEIPT_BUTTON),
                        ) {
                            Text(text = stringResource(R.string.export_receipt_button))
                        }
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
                        if (receipt.merchantAddress != null ||
                            receipt.merchantPhone != null ||
                            receipt.merchantTaxId != null
                        ) {
                            DetailSectionCard(title = stringResource(R.string.merchant_label)) {
                                receipt.merchantAddress?.let { address ->
                                    LabelValueRow(
                                        label = stringResource(R.string.merchant_address_label),
                                        value = address,
                                    )
                                }
                                receipt.merchantPhone?.let { phone ->
                                    LabelValueRow(
                                        label = stringResource(R.string.merchant_phone_label),
                                        value = phone,
                                    )
                                }
                                receipt.merchantTaxId?.let { taxId ->
                                    LabelValueRow(
                                        label = stringResource(R.string.merchant_tax_id_label),
                                        value = taxId,
                                    )
                                }
                            }
                        }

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
                                            item.lineTotalMinor,
                                            receipt.currencyCode,
                                        ) {
                                            MoneyFormatter.formatAmount(
                                                minorUnits = item.lineTotalMinor,
                                                currencyCode = receipt.currencyCode,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            val qtyText = item.quantityMilli
                                                ?.takeIf { it != 1000L }
                                                ?.let {
                                                    stringResource(
                                                        R.string.quantity_format,
                                                        formatQuantityMilli(it),
                                                    )
                                                }
                                            Text(
                                                text = if (qtyText != null) {
                                                    "${item.description} $qtyText"
                                                } else {
                                                    item.description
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
                                        item.unitPriceMinor?.let { unitPrice ->
                                            val formattedUnitPrice = remember(
                                                unitPrice,
                                                receipt.currencyCode,
                                            ) {
                                                MoneyFormatter.formatAmount(
                                                    minorUnits = unitPrice,
                                                    currencyCode = receipt.currencyCode,
                                                )
                                            }
                                            Text(
                                                text = stringResource(
                                                    R.string.item_unit_price_format,
                                                    stringResource(
                                                        R.string.expense_amount_format,
                                                        receipt.currencyCode,
                                                        formattedUnitPrice,
                                                    ),
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        item.discountMinor?.let { itemDiscount ->
                                            val formattedItemDiscount = remember(
                                                itemDiscount,
                                                receipt.currencyCode,
                                            ) {
                                                MoneyFormatter.formatAmount(
                                                    minorUnits = itemDiscount,
                                                    currencyCode = receipt.currencyCode,
                                                )
                                            }
                                            Text(
                                                text = stringResource(
                                                    R.string.item_discount_format,
                                                    stringResource(
                                                        R.string.expense_amount_format,
                                                        receipt.currencyCode,
                                                        formattedItemDiscount,
                                                    ),
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            receipt.serviceChargeAmountMinor != null ||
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
                                receipt.serviceChargeAmountMinor?.let { serviceCharge ->
                                    AmountDetailRow(
                                        label = stringResource(R.string.service_charge_label),
                                        amountMinor = serviceCharge,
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

                        if (receipt.taxLines.isNotEmpty()) {
                            DetailSectionCard(title = stringResource(R.string.tax_breakdown_title)) {
                                receipt.taxLines.forEach { taxLine ->
                                    val rateText = taxLine.rateBasisPoints?.let { rate ->
                                        stringResource(
                                            R.string.tax_rate_format,
                                            formatRateBasisPoints(rate),
                                        )
                                    }
                                    val label = if (rateText != null) {
                                        "${taxLine.name} ($rateText)"
                                    } else {
                                        taxLine.name
                                    }
                                    AmountDetailRow(
                                        label = label,
                                        amountMinor = taxLine.amountMinor,
                                        currencyCode = receipt.currencyCode,
                                    )
                                }
                            }
                        }

                        if (receipt.transactionId != null ||
                            receipt.orderNumber != null ||
                            receipt.receiptNumber != null ||
                            receipt.tableNumber != null ||
                            receipt.cashier != null ||
                            receipt.occurredAt != null
                        ) {
                            DetailSectionCard(title = stringResource(R.string.details_title)) {
                                receipt.transactionId?.let { txnId ->
                                    LabelValueRow(
                                        label = stringResource(R.string.transaction_id_label),
                                        value = txnId,
                                    )
                                }
                                receipt.orderNumber?.let { orderNo ->
                                    LabelValueRow(
                                        label = stringResource(R.string.order_number_label),
                                        value = orderNo,
                                    )
                                }
                                receipt.receiptNumber?.let { receiptNo ->
                                    LabelValueRow(
                                        label = stringResource(R.string.receipt_number_label),
                                        value = receiptNo,
                                    )
                                }
                                receipt.tableNumber?.let { table ->
                                    LabelValueRow(
                                        label = stringResource(R.string.table_number_label),
                                        value = table,
                                    )
                                }
                                receipt.cashier?.let { cashier ->
                                    LabelValueRow(
                                        label = stringResource(R.string.cashier_label),
                                        value = cashier,
                                    )
                                }
                                receipt.occurredAt?.let { receiptDate ->
                                    val formattedReceiptDate = remember(receiptDate, dateTimeFormatter) {
                                        dateTimeFormatter.format(receiptDate)
                                    }
                                    LabelValueRow(
                                        label = stringResource(R.string.date_label),
                                        value = formattedReceiptDate,
                                    )
                                }
                            }
                        }

                        if (receipt.paymentMethod != null ||
                            receipt.cardLast4 != null ||
                            receipt.amountTenderedMinor != null ||
                            receipt.changeGivenMinor != null
                        ) {
                            DetailSectionCard(title = stringResource(R.string.payment_title)) {
                                receipt.paymentMethod?.let { payment ->
                                    LabelValueRow(
                                        label = stringResource(R.string.payment_method_label),
                                        value = payment,
                                    )
                                }
                                receipt.cardLast4?.let { cardLast4 ->
                                    LabelValueRow(
                                        label = stringResource(R.string.card_last4_label),
                                        value = cardLast4,
                                    )
                                }
                                receipt.amountTenderedMinor?.let { tendered ->
                                    AmountDetailRow(
                                        label = stringResource(R.string.amount_tendered_label),
                                        amountMinor = tendered,
                                        currencyCode = receipt.currencyCode,
                                    )
                                }
                                receipt.changeGivenMinor?.let { change ->
                                    AmountDetailRow(
                                        label = stringResource(R.string.change_given_label),
                                        amountMinor = change,
                                        currencyCode = receipt.currencyCode,
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.currency_format, receipt.currencyCode),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (receipt.rawOcrText.isNotBlank()) {
                            DetailSectionCard(title = stringResource(R.string.raw_text_title)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.weight(1f))
                                    TextButton(onClick = { showScannedText = !showScannedText }) {
                                        Text(
                                            text = stringResource(
                                                if (showScannedText) {
                                                    R.string.hide_text_button
                                                } else {
                                                    R.string.show_text_button
                                                },
                                            ),
                                        )
                                    }
                                }
                                if (showScannedText) {
                                    SelectionContainer {
                                        Text(
                                            text = receipt.rawOcrText,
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

                if (showExportDialog) {
                    AlertDialog(
                        onDismissRequest = { showExportDialog = false },
                        title = { Text(text = stringResource(R.string.export_receipt_button)) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        showExportDialog = false
                                        onExportCsvClick()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(SnapSpendTestTags.EXPORT_CSV_BUTTON),
                                ) {
                                    Text(text = stringResource(R.string.export_csv_button))
                                }
                                OutlinedButton(
                                    onClick = {
                                        showExportDialog = false
                                        onExportPdfClick()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(SnapSpendTestTags.EXPORT_PDF_BUTTON),
                                ) {
                                    Text(text = stringResource(R.string.export_pdf_button))
                                }
                                OutlinedButton(
                                    onClick = {
                                        showExportDialog = false
                                        onCopyCsvClick()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(SnapSpendTestTags.COPY_CSV_BUTTON),
                                ) {
                                    Text(text = stringResource(R.string.copy_csv_button))
                                }
                                OutlinedButton(
                                    onClick = {
                                        showExportDialog = false
                                        onShareWhatsAppCsvClick()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(SnapSpendTestTags.SHARE_WHATSAPP_CSV_BUTTON),
                                ) {
                                    Text(text = stringResource(R.string.share_whatsapp_csv_button))
                                }
                                OutlinedButton(
                                    onClick = {
                                        showExportDialog = false
                                        onSaveCsvDownloadsClick()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(SnapSpendTestTags.SAVE_CSV_DOWNLOADS_BUTTON),
                                ) {
                                    Text(text = stringResource(R.string.save_csv_downloads_button))
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showExportDialog = false }) {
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
                                description = "Pour Over",
                                quantityMilli = 2000L,
                                lineTotalMinor = 36000L,
                            ),
                        ),
                        rawOcrText = raw,
                    ),
                ),
            ),
            onBackClick = {},
        )
    }
}
