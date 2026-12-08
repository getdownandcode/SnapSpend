package com.getdownandcode.snapspend.ui.scanreceipt

enum class ReceiptScanError {
    CAPTURE_FAILED,
    CAMERA_UNAVAILABLE,
    NO_TEXT_FOUND,
    RECOGNITION_FAILED,
}

data class ReceiptScanUiState(
    val hasCameraPermission: Boolean = false,
    val shouldShowPermissionRationale: Boolean = false,
    val isCapturing: Boolean = false,
    val isRecognizing: Boolean = false,
    val capturedImagePath: String? = null,
    val recognizedText: String = "",
    val parsedMerchant: String? = null,
    val parsedTotalAmountMinor: Long? = null,
    val parsedCurrencyCode: String = DEFAULT_CURRENCY_CODE,
    val error: ReceiptScanError? = null,
) {
    companion object {
        const val DEFAULT_CURRENCY_CODE = "INR"
    }
}
