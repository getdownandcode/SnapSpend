package com.getdownandcode.snapspend.domain.repository

interface ReceiptTextRecognizer {
    suspend fun recognizeText(imagePath: String): String
}
