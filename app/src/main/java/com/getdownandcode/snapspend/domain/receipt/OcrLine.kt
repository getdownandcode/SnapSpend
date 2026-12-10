package com.getdownandcode.snapspend.domain.receipt

data class OcrLine(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)
