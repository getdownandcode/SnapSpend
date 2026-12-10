package com.getdownandcode.snapspend.domain.usecase

import com.getdownandcode.snapspend.domain.receipt.OcrLine
import com.getdownandcode.snapspend.domain.repository.ReceiptImageStore
import com.getdownandcode.snapspend.domain.repository.ReceiptTextRecognizer
import javax.inject.Inject

class RecognizeReceiptUseCase @Inject constructor(
    private val receiptTextRecognizer: ReceiptTextRecognizer,
    private val receiptImageStore: ReceiptImageStore,
) {
    suspend operator fun invoke(imagePath: String): List<OcrLine> {
        require(imagePath.isNotBlank()) { "Image path must not be blank" }
        return receiptTextRecognizer.recognizeText(imagePath)
    }

    suspend fun newCapturePath(): String = receiptImageStore.newCapturePath()

    suspend fun importUri(uriString: String): String {
        require(uriString.isNotBlank()) { "Image URI must not be blank" }
        return receiptImageStore.copyUriToCapture(uriString)
    }

    suspend fun discard(imagePath: String) {
        if (imagePath.isBlank()) return
        receiptImageStore.deleteCapture(imagePath)
    }
}
