package com.getdownandcode.snapspend.ui.scanreceipt

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.model.formatQuantityMilli
import com.getdownandcode.snapspend.domain.model.formatRateBasisPoints
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import com.getdownandcode.snapspend.domain.receipt.ReceiptValidationCode
import com.getdownandcode.snapspend.domain.receipt.ReceiptValidationIssue
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun ReceiptReviewContent(
    uiState: ReceiptScanUiState,
    innerPadding: PaddingValues,
    draftCallbacks: ReceiptDraftCallbacks,
    receiptImage: ImageBitmap?,
    onContinueClick: () -> Unit,
    onScanAgainClick: () -> Unit,
) {
    val parsed = uiState.parsedReceipt
    var showImageDialog by remember { mutableStateOf(false) }
    var showScannedText by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (receiptImage != null) {
            Image(
                bitmap = receiptImage,
                contentDescription = stringResource(R.string.receipt_image_cd),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showImageDialog = true },
                contentScale = ContentScale.Crop,
            )
        }
        if (parsed != null) {
            val currencyCode = parsed.currencyCode
            val merchantLowConf = (parsed.confidence["merchant"] ?: 1f) < 0.7f
            val totalLowConf = (parsed.confidence["total"] ?: 1f) < 0.7f
            val dateLowConf = (parsed.confidence["date"] ?: 1f) < 0.7f
            val zoneId = remember { ZoneId.systemDefault() }
            val dateText = remember(parsed.occurredAt, zoneId) {
                parsed.occurredAt?.atZone(zoneId)?.toLocalDate()?.toString() ?: ""
            }
            val timeText = remember(parsed.occurredAt, zoneId) {
                parsed.occurredAt?.atZone(zoneId)?.toLocalTime()
                    ?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: ""
            }

            DraftSectionCard(title = stringResource(R.string.merchant_label)) {
                DraftTextField(
                    label = stringResource(R.string.merchant_label),
                    value = parsed.merchant.orEmpty(),
                    onValueChange = draftCallbacks.onMerchantChange,
                    modifier = Modifier.fillMaxWidth(),
                    isError = merchantLowConf,
                    supportingText = if (merchantLowConf) {
                        stringResource(R.string.low_confidence_text)
                    } else {
                        null
                    },
                )
                DraftTextField(
                    label = stringResource(R.string.merchant_address_label),
                    value = parsed.merchantAddress.orEmpty(),
                    onValueChange = draftCallbacks.onMerchantAddressChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftTextField(
                    label = stringResource(R.string.merchant_phone_label),
                    value = parsed.merchantPhone.orEmpty(),
                    onValueChange = draftCallbacks.onMerchantPhoneChange,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardType = KeyboardType.Phone,
                )
                DraftTextField(
                    label = stringResource(R.string.merchant_tax_id_label),
                    value = parsed.merchantTaxId.orEmpty(),
                    onValueChange = draftCallbacks.onMerchantTaxIdChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            DraftSectionCard(title = stringResource(R.string.details_title)) {
                DraftTextField(
                    label = stringResource(R.string.transaction_id_label),
                    value = parsed.transactionId.orEmpty(),
                    onValueChange = draftCallbacks.onTransactionIdChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftTextField(
                    label = stringResource(R.string.order_number_label),
                    value = parsed.orderNumber.orEmpty(),
                    onValueChange = draftCallbacks.onOrderNumberChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftTextField(
                    label = stringResource(R.string.receipt_number_label),
                    value = parsed.receiptNumber.orEmpty(),
                    onValueChange = draftCallbacks.onReceiptNumberChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftTextField(
                    label = stringResource(R.string.table_number_label),
                    value = parsed.tableNumber.orEmpty(),
                    onValueChange = draftCallbacks.onTableNumberChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftTextField(
                    label = stringResource(R.string.cashier_label),
                    value = parsed.cashier.orEmpty(),
                    onValueChange = draftCallbacks.onCashierChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DraftLocalTextField(
                        label = stringResource(R.string.date_label),
                        initialValue = dateText,
                        valueKey = dateText,
                        onValueChange = draftCallbacks.onDateChange,
                        modifier = Modifier.weight(1f),
                        isError = dateLowConf,
                        supportingText = if (dateLowConf) {
                            stringResource(R.string.low_confidence_text)
                        } else {
                            null
                        },
                    )
                    DraftLocalTextField(
                        label = stringResource(R.string.time_label),
                        initialValue = timeText,
                        valueKey = timeText,
                        onValueChange = draftCallbacks.onTimeChange,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            DraftSectionCard(title = stringResource(R.string.items_title)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(SnapSpendTestTags.RECEIPT_ITEMS_LIST),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    parsed.items.forEachIndexed { index, item ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DraftTextField(
                                label = stringResource(R.string.item_description_label),
                                value = item.description,
                                onValueChange = {
                                    draftCallbacks.onItemDescriptionChange(index, it)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DraftQuantityField(
                                    label = stringResource(R.string.quantity_label),
                                    quantityMilli = item.quantityMilli,
                                    onTextChange = {
                                        draftCallbacks.onItemQuantityChange(index, it)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                DraftMoneyField(
                                    label = stringResource(R.string.unit_price_label),
                                    minor = item.unitPriceMinor,
                                    currencyCode = currencyCode,
                                    onTextChange = {
                                        draftCallbacks.onItemUnitPriceChange(index, it)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                DraftMoneyField(
                                    label = stringResource(R.string.item_discount_label),
                                    minor = item.discountMinor,
                                    currencyCode = currencyCode,
                                    onTextChange = {
                                        draftCallbacks.onItemDiscountChange(index, it)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DraftMoneyField(
                                    label = stringResource(R.string.line_total_label),
                                    minor = item.lineTotalMinor,
                                    currencyCode = currencyCode,
                                    onTextChange = {
                                        draftCallbacks.onItemLineTotalChange(index, it)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { draftCallbacks.onRemoveItem(index) }) {
                                    Text(
                                        text = stringResource(R.string.remove_item_button),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                        if (index < parsed.items.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
                OutlinedButton(
                    onClick = draftCallbacks.onAddItem,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.add_item_button))
                }
            }

            DraftSectionCard(title = stringResource(R.string.summary_title)) {
                DraftMoneyField(
                    label = stringResource(R.string.subtotal_label),
                    minor = parsed.subtotalAmountMinor,
                    currencyCode = currencyCode,
                    onTextChange = draftCallbacks.onSubtotalChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftMoneyField(
                    label = stringResource(R.string.discount_label),
                    minor = parsed.discountAmountMinor?.let { -it },
                    currencyCode = currencyCode,
                    onTextChange = draftCallbacks.onDiscountChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftMoneyField(
                    label = stringResource(R.string.service_charge_label),
                    minor = parsed.serviceChargeAmountMinor,
                    currencyCode = currencyCode,
                    onTextChange = draftCallbacks.onServiceChargeChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftMoneyField(
                    label = stringResource(R.string.tip_label),
                    minor = parsed.tipAmountMinor,
                    currencyCode = currencyCode,
                    onTextChange = draftCallbacks.onTipChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftMoneyField(
                    label = stringResource(R.string.round_off_label),
                    minor = parsed.roundOffMinor,
                    currencyCode = currencyCode,
                    onTextChange = draftCallbacks.onRoundOffChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftMoneyField(
                    label = stringResource(R.string.total_label),
                    minor = parsed.totalAmountMinor,
                    currencyCode = currencyCode,
                    onTextChange = draftCallbacks.onGrandTotalChange,
                    modifier = Modifier.fillMaxWidth(),
                    isError = totalLowConf,
                    supportingText = if (totalLowConf) {
                        stringResource(R.string.low_confidence_text)
                    } else {
                        null
                    },
                )
            }

            if (uiState.validationIssues.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        uiState.validationIssues.forEach { issue ->
                            Text(
                                text = validationIssueText(issue, currencyCode),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            DraftSectionCard(title = stringResource(R.string.tax_breakdown_title)) {
                parsed.taxLines.forEachIndexed { index, taxLine ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DraftTextField(
                            label = stringResource(R.string.tax_label),
                            value = taxLine.name,
                            onValueChange = {
                                draftCallbacks.onTaxNameChange(index, it)
                            },
                            modifier = Modifier.weight(1.2f),
                        )
                        DraftRateField(
                            rateBasisPoints = taxLine.rateBasisPoints,
                            onTextChange = { draftCallbacks.onTaxRateChange(index, it) },
                            modifier = Modifier.weight(0.8f),
                        )
                        DraftMoneyField(
                            label = stringResource(R.string.tax_label),
                            minor = taxLine.amountMinor,
                            currencyCode = currencyCode,
                            onTextChange = { draftCallbacks.onTaxAmountChange(index, it) },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { draftCallbacks.onRemoveTaxLine(index) }) {
                            Text(
                                text = stringResource(R.string.remove_item_button),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = draftCallbacks.onAddTaxLine,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.add_tax_line_button))
                }
            }

            DraftSectionCard(title = stringResource(R.string.payment_title)) {
                DraftTextField(
                    label = stringResource(R.string.payment_method_label),
                    value = parsed.paymentMethod.orEmpty(),
                    onValueChange = draftCallbacks.onPaymentMethodChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftTextField(
                    label = stringResource(R.string.card_last4_label),
                    value = parsed.cardLast4.orEmpty(),
                    onValueChange = draftCallbacks.onCardLast4Change,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardType = KeyboardType.Number,
                )
                DraftMoneyField(
                    label = stringResource(R.string.amount_tendered_label),
                    minor = parsed.amountTenderedMinor,
                    currencyCode = currencyCode,
                    onTextChange = draftCallbacks.onAmountTenderedChange,
                    modifier = Modifier.fillMaxWidth(),
                )
                DraftMoneyField(
                    label = stringResource(R.string.change_given_label),
                    minor = parsed.changeGivenMinor,
                    currencyCode = currencyCode,
                    onTextChange = draftCallbacks.onChangeGivenChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Text(
                text = stringResource(R.string.currency_format, currencyCode),
                style = MaterialTheme.typography.bodyMedium,
            )

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.raw_text_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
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
                                text = parsed.rawOcrText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(SnapSpendTestTags.RECEIPT_RAW_TEXT),
                            )
                        }
                    }
                }
            }
        }
        Button(
            onClick = onContinueClick,
            enabled = parsed != null,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(SnapSpendTestTags.USE_RECOGNIZED_TEXT_BUTTON),
        ) {
            Text(text = stringResource(R.string.use_recognized_text_button))
        }
        OutlinedButton(
            onClick = onScanAgainClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(SnapSpendTestTags.SCAN_AGAIN_BUTTON),
        ) {
            Text(text = stringResource(R.string.scan_again_button))
        }
    }

    if (showImageDialog && receiptImage != null) {
        Dialog(onDismissRequest = { showImageDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Image(
                    bitmap = receiptImage,
                    contentDescription = stringResource(R.string.receipt_image_cd),
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.FillWidth,
                )
            }
        }
    }
}

@Composable
private fun DraftSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            content()
        }
    }
}

@Composable
private fun DraftTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    isError: Boolean = false,
    supportingText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(text = label) },
        singleLine = true,
        modifier = if (testTag != null) modifier.testTag(testTag) else modifier,
        isError = isError,
        supportingText = supportingText?.let { text -> { Text(text = text) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

@Composable
private fun DraftLocalTextField(
    label: String,
    initialValue: String,
    valueKey: Any?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    var text by remember(valueKey) { mutableStateOf(initialValue) }
    DraftTextField(
        label = label,
        value = text,
        onValueChange = { incoming ->
            text = incoming
            onValueChange(incoming)
        },
        modifier = modifier,
        isError = isError,
        supportingText = supportingText,
    )
}

@Composable
private fun DraftMoneyField(
    label: String,
    minor: Long?,
    currencyCode: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    val formatted = remember(minor, currencyCode) {
        minor?.let { MoneyFormatter.formatAmount(it, currencyCode) }.orEmpty()
    }
    DraftFormattedField(
        label = label,
        formattedValue = formatted,
        onTextChange = onTextChange,
        modifier = modifier,
        testTag = testTag,
        isError = isError,
        supportingText = supportingText,
    )
}

@Composable
private fun DraftQuantityField(
    label: String,
    quantityMilli: Long?,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatted = remember(quantityMilli) {
        quantityMilli?.let(::formatQuantityMilli).orEmpty()
    }
    DraftFormattedField(
        label = label,
        formattedValue = formatted,
        onTextChange = onTextChange,
        modifier = modifier,
    )
}

@Composable
private fun DraftRateField(
    rateBasisPoints: Int?,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatted = remember(rateBasisPoints) {
        rateBasisPoints?.let(::formatRateBasisPoints).orEmpty()
    }
    DraftFormattedField(
        label = stringResource(R.string.tax_rate_label),
        formattedValue = formatted,
        onTextChange = onTextChange,
        modifier = modifier,
    )
}

@Composable
private fun DraftFormattedField(
    label: String,
    formattedValue: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    var text by remember { mutableStateOf(formattedValue) }
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(formattedValue, isFocused) {
        if (!isFocused && text != formattedValue) {
            text = formattedValue
        }
    }
    val fieldModifier = (if (testTag != null) modifier.testTag(testTag) else modifier)
        .onFocusChanged { isFocused = it.isFocused }
    OutlinedTextField(
        value = text,
        onValueChange = { incoming ->
            text = incoming
            onTextChange(incoming)
        },
        label = { Text(text = label) },
        singleLine = true,
        modifier = fieldModifier,
        isError = isError,
        supportingText = supportingText?.let { supporting -> { Text(text = supporting) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
private fun validationIssueText(issue: ReceiptValidationIssue, currencyCode: String): String {
    val expectedText = stringResource(
        R.string.expense_amount_format,
        currencyCode,
        MoneyFormatter.formatAmount(issue.expectedMinor, currencyCode),
    )
    val actualText = stringResource(
        R.string.expense_amount_format,
        currencyCode,
        MoneyFormatter.formatAmount(issue.actualMinor, currencyCode),
    )
    return when (issue.code) {
        ReceiptValidationCode.ITEMS_SUM_MISMATCH -> stringResource(
            R.string.validation_items_mismatch,
            actualText,
            expectedText,
        )
        ReceiptValidationCode.TOTAL_MISMATCH -> stringResource(
            R.string.validation_total_mismatch,
            expectedText,
            actualText,
        )
        ReceiptValidationCode.ITEM_LINE_MISMATCH -> stringResource(
            R.string.validation_item_line_mismatch,
            (issue.itemIndex ?: 0) + 1,
        )
    }
}
