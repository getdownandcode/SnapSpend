package com.getdownandcode.snapspend.domain.repository

interface ReceiptImageStore {
    suspend fun newCapturePath(): String
    suspend fun deleteCapture(imagePath: String)
}
