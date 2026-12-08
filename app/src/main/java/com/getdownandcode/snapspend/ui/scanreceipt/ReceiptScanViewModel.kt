package com.getdownandcode.snapspend.ui.scanreceipt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.usecase.ParseReceiptTextUseCase
import com.getdownandcode.snapspend.domain.usecase.RecognizeReceiptUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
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
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReceiptScanUiState())
    val uiState: StateFlow<ReceiptScanUiState> = _uiState.asStateFlow()

    fun onPermissionChanged(granted: Boolean, shouldShowRationale: Boolean) {
        _uiState.update { state ->
            state.copy(
                hasCameraPermission = granted,
                shouldShowPermissionRationale = shouldShowRationale,
                error = if (granted && state.error == ReceiptScanError.CAMERA_UNAVAILABLE) {
                    null
                } else {
                    state.error
                },
            )
        }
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

    fun onPhotoCaptured(imagePath: String) {
        _uiState.update {
            it.copy(
                isCapturing = false,
                isRecognizing = true,
                capturedImagePath = imagePath,
                recognizedText = "",
                parsedMerchant = null,
                parsedTotalAmountMinor = null,
                parsedCurrencyCode = ReceiptScanUiState.DEFAULT_CURRENCY_CODE,
                error = null,
            )
        }
        viewModelScope.launch {
            try {
                val text = recognizeReceiptUseCase(imagePath)
                if (text.isBlank()) {
                    _uiState.update {
                        it.copy(
                            recognizedText = "",
                            parsedMerchant = null,
                            parsedTotalAmountMinor = null,
                            parsedCurrencyCode = ReceiptScanUiState.DEFAULT_CURRENCY_CODE,
                            error = ReceiptScanError.NO_TEXT_FOUND,
                        )
                    }
                } else {
                    val parsed = parseReceiptTextUseCase(text)
                    _uiState.update {
                        it.copy(
                            recognizedText = text,
                            parsedMerchant = parsed.merchant,
                            parsedTotalAmountMinor = parsed.totalAmountMinor,
                            parsedCurrencyCode = parsed.currencyCode,
                            error = null,
                        )
                    }
                }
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

    fun onRecognizedTextChange(text: String) {
        val parsed = if (text.isBlank()) null else parseReceiptTextUseCase(text)
        _uiState.update { state ->
            state.copy(
                recognizedText = text,
                parsedMerchant = parsed?.merchant,
                parsedTotalAmountMinor = parsed?.totalAmountMinor,
                parsedCurrencyCode = parsed?.currencyCode
                    ?: ReceiptScanUiState.DEFAULT_CURRENCY_CODE,
                error = if (state.error == ReceiptScanError.NO_TEXT_FOUND && text.isNotBlank()) {
                    null
                } else {
                    state.error
                },
            )
        }
    }

    fun onScanAgain() {
        resetCaptureState()
    }

    fun onDiscard() {
        resetCaptureState()
    }

    private fun resetCaptureState() {
        val pathToDiscard = _uiState.value.capturedImagePath
        _uiState.update {
            it.copy(
                isCapturing = false,
                isRecognizing = false,
                capturedImagePath = null,
                recognizedText = "",
                parsedMerchant = null,
                parsedTotalAmountMinor = null,
                parsedCurrencyCode = ReceiptScanUiState.DEFAULT_CURRENCY_CODE,
                error = null,
            )
        }
        if (pathToDiscard != null) {
            viewModelScope.launch {
                withContext(NonCancellable) {
                    try {
                        recognizeReceiptUseCase.discard(pathToDiscard)
                    } catch (_: Exception) {
                        // Ignore cleanup errors for temporary capture files.
                    }
                }
            }
        }
    }

    override fun onCleared() {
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
