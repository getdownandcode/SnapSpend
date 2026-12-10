package com.getdownandcode.snapspend.domain.model

import java.time.Instant

data class ReceiptLineItem(
    val name: String,
    val quantity: Int?,
    val amountMinor: Long,
)

data class ReceiptDetails(
    val merchant: String?,
    val totalAmountMinor: Long?,
    val subtotalAmountMinor: Long?,
    val taxAmountMinor: Long?,
    val tipAmountMinor: Long?,
    val transactionId: String?,
    val receiptNumber: String?,
    val paymentMethod: String?,
    val occurredAt: Instant?,
    val currencyCode: String,
    val items: List<ReceiptLineItem>,
    val rawText: String,
    val discountAmountMinor: Long? = null,
    val roundOffMinor: Long? = null,
)
