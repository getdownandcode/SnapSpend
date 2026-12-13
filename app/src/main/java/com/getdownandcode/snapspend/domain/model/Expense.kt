package com.getdownandcode.snapspend.domain.model

import java.time.Instant

data class Expense(
    val id: Long,
    val amountMinor: Long,
    val currencyCode: String,
    val merchant: String,
    val note: String?,
    val occurredAt: Instant,
    val receipt: ReceiptDetails? = null,
    val category: String? = null,
)
