package com.getdownandcode.snapspend.domain.repository

import com.getdownandcode.snapspend.domain.receipt.OcrLine

interface ReceiptTextRecognizer {
    suspend fun recognizeText(imagePath: String): List<OcrLine>
}
