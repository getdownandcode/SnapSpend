package com.getdownandcode.snapspend.ui.scanreceipt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.repository.PendingReceiptHolder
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
    private val pendingReceiptHolder: PendingReceiptHolder,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReceiptScanUiState())
    val uiState: StateFlow<ReceiptScanUiState> = _uiState.asStateFlow()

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
                val lines = recognizeReceiptUseCase(imagePath)
                val parsed = parseReceiptTextUseCase(lines)
                if (parsed.rawText.isBlank()) {
                    _uiState.update {
                        it.copy(
                            recognizedText = "",
                            parsedReceipt = null,
                            error = ReceiptScanError.NO_TEXT_FOUND,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            recognizedText = parsed.rawText,
                            parsedReceipt = parsed,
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
                parsedReceipt = parsed,
                error = if (state.error == ReceiptScanError.NO_TEXT_FOUND && text.isNotBlank()) {
                    null
                } else {
                    state.error
                },
            )
        }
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
        _uiState.update {
            it.copy(
                isCapturing = false,
                isRecognizing = false,
                capturedImagePath = null,
                recognizedText = "",
                parsedReceipt = null,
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
