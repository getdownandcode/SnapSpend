package com.getdownandcode.snapspend.domain.repository

interface ReceiptImageStore {
    suspend fun newCapturePath(): String
    suspend fun copyUriToCapture(uriString: String): String
    suspend fun deleteCapture(imagePath: String)
}
