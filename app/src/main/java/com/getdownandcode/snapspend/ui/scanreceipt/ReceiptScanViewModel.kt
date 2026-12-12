package com.getdownandcode.snapspend.ui.scanreceipt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.parseQuantityMilli
import com.getdownandcode.snapspend.domain.money.MoneyParser
import com.getdownandcode.snapspend.domain.model.ReceiptTaxLine
import com.getdownandcode.snapspend.domain.receipt.ReceiptValidator
import com.getdownandcode.snapspend.domain.repository.PendingReceiptHolder
import com.getdownandcode.snapspend.domain.usecase.ParseReceiptTextUseCase
import com.getdownandcode.snapspend.domain.usecase.RecognizeReceiptUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ReceiptScanViewModel @Inject constructor(
    private val recognizeReceiptUseCase: RecognizeReceiptUseCase,
    private val parseReceiptTextUseCase: ParseReceiptTextUseCase,
    private val pendingReceiptHolder: PendingReceiptHolder,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReceiptScanUiState())
    val uiState: StateFlow<ReceiptScanUiState> = _uiState.asStateFlow()

    private var totalOverridden: Boolean = false

    fun onPermissionRequested() {
        _uiState.update { it.copy(hasRequestedCameraPermission = true) }
    }

    fun onPermissionChanged(granted: Boolean, shouldShowRationale: Boolean) {
        _uiState.update { state ->
            state.copy(
                hasCameraPermission = granted,
                shouldShowPermissionRationale = shouldShowRationale,
                hasRequestedCameraPermission = if (granted) {
                    false
                } else {
                    state.hasRequestedCameraPermission
                },
                error = if (granted && state.error == ReceiptScanError.CAMERA_UNAVAILABLE) {
                    null
                } else {
                    state.error
                },
            )
        }
    }

    fun onFlashToggle() {
        _uiState.update { it.copy(isFlashOn = !it.isFlashOn) }
    }

    suspend fun newCapturePath(): String? {
        return try {
            recognizeReceiptUseCase.newCapturePath()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _uiState.update {
                it.copy(
                    isCapturing = false,
                    error = ReceiptScanError.CAPTURE_FAILED,
                )
            }
            null
        }
    }

    fun onCaptureStarted(imagePath: String) {
        _uiState.update {
            it.copy(
                isCapturing = true,
                capturedImagePath = imagePath,
                error = null,
            )
        }
    }

    fun onImagePicked(uriString: String) {
        if (_uiState.value.isCapturing || _uiState.value.isRecognizing) return
        val previousPath = _uiState.value.capturedImagePath
        _uiState.update {
            it.copy(
                isCapturing = false,
                isRecognizing = true,
                capturedImagePath = null,
                recognizedText = "",
                parsedReceipt = null,
                error = null,
            )
        }
        viewModelScope.launch {
            if (previousPath != null) {
                discardSafely(previousPath)
            }
            try {
                val path = recognizeReceiptUseCase.importUri(uriString)
                _uiState.update { it.copy(capturedImagePath = path) }
                runRecognition(path)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(error = ReceiptScanError.RECOGNITION_FAILED)
                }
            } finally {
                _uiState.update {
                    it.copy(isRecognizing = false)
                }
            }
        }
    }

    fun onPhotoCaptured(imagePath: String) {
        _uiState.update {
            it.copy(
                isCapturing = false,
                isRecognizing = true,
                capturedImagePath = imagePath,
                recognizedText = "",
                parsedReceipt = null,
                error = null,
            )
        }
        viewModelScope.launch {
            try {
                runRecognition(imagePath)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(error = ReceiptScanError.RECOGNITION_FAILED)
                }
            } finally {
                _uiState.update {
                    it.copy(isRecognizing = false)
                }
            }
        }
    }

    private suspend fun runRecognition(imagePath: String) {
        val lines = recognizeReceiptUseCase(imagePath)
        val parsed = parseReceiptTextUseCase(lines)
        if (parsed.rawOcrText.isBlank()) {
            totalOverridden = false
            _uiState.update {
                it.copy(
                    recognizedText = "",
                    parsedReceipt = null,
                    validationIssues = emptyList(),
                    error = ReceiptScanError.NO_TEXT_FOUND,
                )
            }
        } else {
            totalOverridden = false
            _uiState.update {
                it.copy(
                    recognizedText = parsed.rawOcrText,
                    parsedReceipt = parsed,
                    validationIssues = ReceiptValidator.validate(parsed),
                    error = null,
                )
            }
        }
    }

    fun onCaptureFailed() {
        _uiState.update {
            it.copy(
                isCapturing = false,
                error = ReceiptScanError.CAPTURE_FAILED,
            )
        }
    }

    fun onCameraBindingFailed() {
        _uiState.update {
            it.copy(
                isCapturing = false,
                isRecognizing = false,
                error = ReceiptScanError.CAMERA_UNAVAILABLE,
            )
        }
    }

    fun onMerchantChange(value: String) =
        updateDraftScalar("merchant") { it.copy(merchant = value.ifBlank { null }) }

    fun onMerchantAddressChange(value: String) =
        updateDraftScalar("merchant") { it.copy(merchantAddress = value.ifBlank { null }) }

    fun onMerchantPhoneChange(value: String) =
        updateDraftScalar("merchant") { it.copy(merchantPhone = value.ifBlank { null }) }

    fun onMerchantTaxIdChange(value: String) =
        updateDraftScalar("merchant") { it.copy(merchantTaxId = value.ifBlank { null }) }

    fun onTransactionIdChange(value: String) =
        updateDraftScalar("transactionId") { it.copy(transactionId = value.ifBlank { null }) }

    fun onOrderNumberChange(value: String) =
        updateDraftScalar("orderNumber") { it.copy(orderNumber = value.ifBlank { null }) }

    fun onReceiptNumberChange(value: String) =
        updateDraftScalar("receiptNumber") { it.copy(receiptNumber = value.ifBlank { null }) }

    fun onTableNumberChange(value: String) =
        updateDraftScalar("transactionId") { it.copy(tableNumber = value.ifBlank { null }) }

    fun onCashierChange(value: String) =
        updateDraftScalar("transactionId") { it.copy(cashier = value.ifBlank { null }) }

    fun onPaymentMethodChange(value: String) =
        updateDraftScalar("paymentMethod") { it.copy(paymentMethod = value.ifBlank { null }) }

    fun onCardLast4Change(value: String) {
        val cleaned = value.filter { it.isDigit() }.takeLast(4)
        updateDraftScalar("paymentMethod") { it.copy(cardLast4 = cleaned.ifEmpty { null }) }
    }

    fun onDateChange(value: String) {
        val current = _uiState.value.parsedReceipt ?: return
        val date = try {
            LocalDate.parse(value.trim())
        } catch (_: Exception) {
            return
        }
        val time = current.occurredAt?.atZone(ZoneId.systemDefault())?.toLocalTime()
            ?: LocalTime.MIDNIGHT
        applyDraftEdit(
            draft = current.copy(
                occurredAt = LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant(),
            ),
            recalculate = false,
            editedKeys = listOf("date"),
        )
    }

    fun onTimeChange(value: String) {
        val current = _uiState.value.parsedReceipt ?: return
        val time = try {
            LocalTime.parse(value.trim())
        } catch (_: Exception) {
            return
        }
        val date = current.occurredAt?.atZone(ZoneId.systemDefault())?.toLocalDate()
            ?: LocalDate.now()
        applyDraftEdit(
            draft = current.copy(
                occurredAt = LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant(),
            ),
            recalculate = false,
            editedKeys = listOf("date"),
        )
    }

    fun onSubtotalChange(text: String) =
        updateMoneyField("subtotal", text) { draft, minor -> draft.copy(subtotalAmountMinor = minor) }

    fun onDiscountChange(text: String) {
        val current = _uiState.value.parsedReceipt ?: return
        val magnitude = parseMoneyOrNull(text.removePrefix("-").trim(), current.currencyCode)
        if (text.isNotBlank() && magnitude == null) return
        applyDraftEdit(
            draft = current.copy(discountAmountMinor = magnitude?.let { -it }),
            editedKeys = listOf("discount"),
        )
    }

    fun onServiceChargeChange(text: String) =
        updateMoneyField("serviceCharge", text) { draft, minor ->
            draft.copy(serviceChargeAmountMinor = minor)
        }

    fun onTipChange(text: String) =
        updateMoneyField("tip", text) { draft, minor -> draft.copy(tipAmountMinor = minor) }

    fun onRoundOffChange(text: String) {
        val current = _uiState.value.parsedReceipt ?: return
        val trimmed = text.trim()
        val negative = trimmed.startsWith("-")
        val magnitude = parseMoneyOrNull(trimmed.removePrefix("-"), current.currencyCode)
        if (trimmed.isNotEmpty() && magnitude == null) return
        val signed = magnitude?.let { if (negative) -it else it }
        applyDraftEdit(
            draft = current.copy(roundOffMinor = signed),
            editedKeys = listOf("roundOff"),
        )
    }

    fun onGrandTotalChange(text: String) {
        val current = _uiState.value.parsedReceipt ?: return
        val parsed = parseMoneyOrNull(text, current.currencyCode)
        if (text.isNotBlank() && parsed == null) return
        totalOverridden = true
        applyDraftEdit(
            draft = current.copy(totalAmountMinor = parsed),
            recalculate = false,
            editedKeys = listOf("total"),
        )
    }

    fun onAmountTenderedChange(text: String) =
        updateMoneyField("paymentMethod", text) { draft, minor ->
            draft.copy(amountTenderedMinor = minor)
        }

    fun onChangeGivenChange(text: String) =
        updateMoneyField("paymentMethod", text) { draft, minor ->
            draft.copy(changeGivenMinor = minor)
        }

    fun onItemDescriptionChange(index: Int, value: String) =
        updateItem(index) { it.copy(description = value) }

    fun onItemQuantityChange(index: Int, value: String) {
        val parsed = if (value.isBlank()) null else parseQuantityMilli(value) ?: return
        updateItem(index) { it.copy(quantityMilli = parsed) }
    }

    fun onItemUnitPriceChange(index: Int, text: String) {
        val current = _uiState.value.parsedReceipt ?: return
        val parsed = parseMoneyOrNull(text, current.currencyCode)
        if (text.isNotBlank() && parsed == null) return
        updateItem(index) { it.copy(unitPriceMinor = parsed) }
    }

    fun onItemLineTotalChange(index: Int, text: String) {
        val current = _uiState.value.parsedReceipt ?: return
        val parsed = if (text.isBlank()) 0L else parseMoneyOrNull(text, current.currencyCode) ?: return
        updateItem(index) { it.copy(lineTotalMinor = parsed) }
    }

    fun onItemDiscountChange(index: Int, text: String) {
        val current = _uiState.value.parsedReceipt ?: return
        val parsed = parseMoneyOrNull(text.removePrefix("-").trim(), current.currencyCode)
        if (text.isNotBlank() && parsed == null) return
        updateItem(index) { it.copy(discountMinor = parsed) }
    }

    fun onAddItem() {
        val current = _uiState.value.parsedReceipt ?: return
        applyDraftEdit(
            draft = current.copy(
                items = current.items + com.getdownandcode.snapspend.domain.model.ReceiptLineItem(
                    description = "",
                    quantityMilli = 1000L,
                    lineTotalMinor = 0L,
                ),
            ),
        )
    }

    fun onRemoveItem(index: Int) {
        val current = _uiState.value.parsedReceipt ?: return
        if (index !in current.items.indices) return
        applyDraftEdit(draft = current.copy(items = current.items.filterIndexed { i, _ -> i != index }))
    }

    fun onTaxNameChange(index: Int, value: String) =
        updateTaxLine(index) { it.copy(name = value) }

    fun onTaxRateChange(index: Int, text: String) {
        val parsed = if (text.isBlank()) null else parsePercentToBasisPoints(text) ?: return
        updateTaxLine(index) { it.copy(rateBasisPoints = parsed) }
    }

    fun onTaxAmountChange(index: Int, text: String) {
        val current = _uiState.value.parsedReceipt ?: return
        val parsed = if (text.isBlank()) 0L else parseMoneyOrNull(text, current.currencyCode) ?: return
        updateTaxLine(index) { it.copy(amountMinor = parsed) }
    }

    fun onAddTaxLine() {
        val current = _uiState.value.parsedReceipt ?: return
        val newLines = current.taxLines + ReceiptTaxLine(name = "TAX", amountMinor = 0L)
        applyDraftEdit(
            draft = current.copy(
                taxLines = newLines,
                taxAmountMinor = newLines.sumOf { it.amountMinor }.takeIf { newLines.isNotEmpty() },
            ),
        )
    }

    fun onRemoveTaxLine(index: Int) {
        val current = _uiState.value.parsedReceipt ?: return
        if (index !in current.taxLines.indices) return
        val newLines = current.taxLines.filterIndexed { i, _ -> i != index }
        applyDraftEdit(
            draft = current.copy(
                taxLines = newLines,
                taxAmountMinor = newLines.sumOf { it.amountMinor }.takeIf { newLines.isNotEmpty() },
            ),
        )
    }

    private fun updateDraftScalar(confidenceKey: String, transform: (ReceiptDetails) -> ReceiptDetails) {
        val current = _uiState.value.parsedReceipt ?: return
        applyDraftEdit(draft = transform(current), recalculate = false, editedKeys = listOf(confidenceKey))
    }

    private fun updateMoneyField(
        confidenceKey: String,
        text: String,
        transform: (ReceiptDetails, Long?) -> ReceiptDetails,
    ) {
        val current = _uiState.value.parsedReceipt ?: return
        val parsed = parseMoneyOrNull(text, current.currencyCode)
        if (text.isNotBlank() && parsed == null) return
        applyDraftEdit(draft = transform(current, parsed), editedKeys = listOf(confidenceKey))
    }

    private fun updateItem(index: Int, transform: (com.getdownandcode.snapspend.domain.model.ReceiptLineItem) -> com.getdownandcode.snapspend.domain.model.ReceiptLineItem) {
        val current = _uiState.value.parsedReceipt ?: return
        if (index !in current.items.indices) return
        applyDraftEdit(
            draft = current.copy(
                items = current.items.mapIndexed { i, item -> if (i == index) transform(item) else item },
            ),
        )
    }

    private fun updateTaxLine(
        index: Int,
        transform: (ReceiptTaxLine) -> ReceiptTaxLine,
    ) {
        val current = _uiState.value.parsedReceipt ?: return
        if (index !in current.taxLines.indices) return
        val newLines = current.taxLines.mapIndexed { i, taxLine ->
            if (i == index) transform(taxLine) else taxLine
        }
        applyDraftEdit(
            draft = current.copy(
                taxLines = newLines,
                taxAmountMinor = newLines.sumOf { it.amountMinor }.takeIf { newLines.isNotEmpty() },
            ),
            editedKeys = listOf("tax"),
        )
    }

    private fun applyDraftEdit(
        draft: ReceiptDetails,
        recalculate: Boolean = true,
        editedKeys: List<String> = emptyList(),
    ) {
        val withoutConfidence = if (editedKeys.isEmpty()) {
            draft
        } else {
            draft.copy(confidence = draft.confidence - editedKeys.toSet())
        }
        val updated = if (recalculate) recalculateTotals(withoutConfidence) else withoutConfidence
        _uiState.update {
            it.copy(
                parsedReceipt = updated,
                validationIssues = ReceiptValidator.validate(updated),
            )
        }
    }

    private fun recalculateTotals(draft: ReceiptDetails): ReceiptDetails {
        val base = draft.subtotalAmountMinor ?: draft.items.sumOf { it.lineTotalMinor }
            .takeIf { draft.items.isNotEmpty() }
        var result = draft
        if (draft.items.isNotEmpty()) {
            result = result.copy(subtotalAmountMinor = draft.items.sumOf { it.lineTotalMinor })
        }
        if (!totalOverridden) {
            val effectiveBase = result.subtotalAmountMinor ?: base
            if (effectiveBase != null) {
                val computed = effectiveBase +
                    (result.serviceChargeAmountMinor ?: 0L) +
                    (result.taxAmountMinor ?: 0L) +
                    (result.tipAmountMinor ?: 0L) +
                    (result.discountAmountMinor ?: 0L) +
                    (result.roundOffMinor ?: 0L)
                if (computed > 0L) {
                    result = result.copy(totalAmountMinor = computed)
                }
            }
        }
        return result
    }

    private fun parseMoneyOrNull(text: String, currencyCode: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return MoneyParser.parseToMinorUnits(trimmed, currencyCode)
    }

    private fun parsePercentToBasisPoints(raw: String): Int? {
        val trimmed = raw.trim().removeSuffix("%").trim()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split(".")
        if (parts.size > 2) return null
        val whole = parts[0].toIntOrNull() ?: return null
        val fraction = if (parts.size == 2) parts[1].padEnd(2, '0').take(2) else "00"
        val fractionValue = fraction.toIntOrNull() ?: return null
        return whole * 100 + fractionValue
    }

    fun prepareContinue(): ReceiptDetails? {
        val state = _uiState.value
        val receipt = state.parsedReceipt
            ?: state.recognizedText.takeIf { it.isNotBlank() }?.let { parseReceiptTextUseCase(it) }
        pendingReceiptHolder.set(receipt)
        return receipt
    }

    fun onScanAgain() {
        resetCaptureState()
    }

    fun onDiscard() {
        resetCaptureState()
    }

    private fun resetCaptureState() {
        val pathToDiscard = _uiState.value.capturedImagePath
        pendingReceiptHolder.clear()
        totalOverridden = false
        _uiState.update {
            it.copy(
                isCapturing = false,
                isRecognizing = false,
                capturedImagePath = null,
                recognizedText = "",
                parsedReceipt = null,
                validationIssues = emptyList(),
                error = null,
            )
        }
        if (pathToDiscard != null) {
            viewModelScope.launch {
                discardSafely(pathToDiscard)
            }
        }
    }

    private suspend fun discardSafely(imagePath: String) {
        withContext(NonCancellable) {
            try {
                recognizeReceiptUseCase.discard(imagePath)
            } catch (_: Exception) {
                // Ignore cleanup errors for temporary capture files.
            }
        }
    }

    override fun onCleared() {
        pendingReceiptHolder.clear()
        val remainingPath = _uiState.value.capturedImagePath
        if (remainingPath != null) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    recognizeReceiptUseCase.discard(remainingPath)
                } catch (_: Exception) {
                    // Best-effort cleanup when leaving the scan flow.
                }
            }
        }
    }
}
