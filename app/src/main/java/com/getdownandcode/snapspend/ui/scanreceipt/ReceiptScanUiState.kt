package com.getdownandcode.snapspend.ui.scanreceipt

import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.receipt.ReceiptValidationIssue

enum class ReceiptScanError {
    CAPTURE_FAILED,
    CAMERA_UNAVAILABLE,
    NO_TEXT_FOUND,
    RECOGNITION_FAILED,
}

data class ReceiptScanUiState(
    val hasCameraPermission: Boolean = false,
    val shouldShowPermissionRationale: Boolean = false,
    val hasRequestedCameraPermission: Boolean = false,
    val isCapturing: Boolean = false,
    val isRecognizing: Boolean = false,
    val isFlashOn: Boolean = false,
    val capturedImagePath: String? = null,
    val recognizedText: String = "",
    val parsedReceipt: ReceiptDetails? = null,
    val validationIssues: List<ReceiptValidationIssue> = emptyList(),
    val error: ReceiptScanError? = null,
) {
    val isPermanentlyDenied: Boolean
        get() = hasRequestedCameraPermission &&
            !hasCameraPermission &&
            !shouldShowPermissionRationale

    val isTorchOn: Boolean
        get() = isFlashOn && hasCameraPermission && error == null && capturedImagePath == null
}
