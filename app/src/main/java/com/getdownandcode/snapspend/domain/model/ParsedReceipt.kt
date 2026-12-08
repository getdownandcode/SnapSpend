package com.getdownandcode.snapspend.domain.model

data class ParsedReceipt(
    val merchant: String?,
    val totalAmountMinor: Long?,
    val currencyCode: String,
    val rawText: String,
)
