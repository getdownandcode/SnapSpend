package com.getdownandcode.snapspend.data.repository

import com.getdownandcode.snapspend.data.local.ExpenseEntity
import com.getdownandcode.snapspend.data.local.ExpenseWithReceipt
import com.getdownandcode.snapspend.data.local.ReceiptEntity
import com.getdownandcode.snapspend.data.local.ReceiptItemEntity
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import java.time.Instant
import java.util.Currency
import java.util.Locale

private const val FALLBACK_CURRENCY_CODE = "INR"

private fun sanitizeCurrencyCode(raw: String): String {
    val normalized = raw.trim().uppercase(Locale.ROOT)
    if (normalized.length != 3 || normalized.any { it !in 'A'..'Z' }) {
        return FALLBACK_CURRENCY_CODE
    }
    return try {
        val digits = Currency.getInstance(normalized).defaultFractionDigits
        if (digits >= 0) normalized else FALLBACK_CURRENCY_CODE
    } catch (_: IllegalArgumentException) {
        FALLBACK_CURRENCY_CODE
    }
}

fun ExpenseEntity.toDomain(): Expense = Expense(
    id = id,
    amountMinor = amountMinor,
    currencyCode = sanitizeCurrencyCode(currencyCode),
    merchant = merchant,
    note = note,
    occurredAt = Instant.ofEpochMilli(occurredAtEpochMillis),
)

fun ExpenseWithReceipt.toDomain(): Expense {
    val domainReceipt = receipt?.let { receiptWithItems ->
        val receiptEntity = receiptWithItems.receipt
        ReceiptDetails(
            merchant = expense.merchant,
            totalAmountMinor = receiptEntity.totalAmountMinor,
            subtotalAmountMinor = receiptEntity.subtotalAmountMinor,
            taxAmountMinor = receiptEntity.taxAmountMinor,
            tipAmountMinor = receiptEntity.tipAmountMinor,
            transactionId = receiptEntity.transactionId,
            receiptNumber = receiptEntity.receiptNumber,
            paymentMethod = receiptEntity.paymentMethod,
            occurredAt = Instant.ofEpochMilli(expense.occurredAtEpochMillis),
            currencyCode = sanitizeCurrencyCode(receiptEntity.currencyCode),
            items = receiptWithItems.items
                .sortedBy { it.position }
                .map { item ->
                    ReceiptLineItem(
                        name = item.name,
                        quantity = item.quantity,
                        amountMinor = item.amountMinor,
                    )
                },
            rawText = receiptEntity.rawText,
            discountAmountMinor = receiptEntity.discountAmountMinor,
            roundOffMinor = receiptEntity.roundOffMinor,
        )
    }
    return expense.toDomain().copy(receipt = domainReceipt)
}

private fun buildExpenseEntity(
    id: Long,
    amountMinor: Long,
    currencyCode: String,
    merchant: String,
    note: String?,
    occurredAt: Instant,
    createdAtEpochMillis: Long,
): ExpenseEntity = ExpenseEntity(
    id = id,
    amountMinor = amountMinor,
    currencyCode = sanitizeCurrencyCode(currencyCode),
    merchant = merchant.trim(),
    note = note?.trim()?.takeIf { it.isNotEmpty() },
    occurredAtEpochMillis = occurredAt.toEpochMilli(),
    createdAtEpochMillis = createdAtEpochMillis,
)

fun NewExpense.toEntity(createdAtEpochMillis: Long): ExpenseEntity = buildExpenseEntity(
    id = 0L,
    amountMinor = amountMinor,
    currencyCode = currencyCode,
    merchant = merchant,
    note = note,
    occurredAt = occurredAt,
    createdAtEpochMillis = createdAtEpochMillis,
)

fun Expense.toEntity(createdAtEpochMillis: Long): ExpenseEntity = buildExpenseEntity(
    id = id,
    amountMinor = amountMinor,
    currencyCode = currencyCode,
    merchant = merchant,
    note = note,
    occurredAt = occurredAt,
    createdAtEpochMillis = createdAtEpochMillis,
)

fun ReceiptDetails.toEntity(expenseId: Long = 0L): ReceiptEntity = ReceiptEntity(
    expenseId = expenseId,
    totalAmountMinor = totalAmountMinor,
    subtotalAmountMinor = subtotalAmountMinor,
    taxAmountMinor = taxAmountMinor,
    tipAmountMinor = tipAmountMinor,
    transactionId = transactionId,
    receiptNumber = receiptNumber,
    paymentMethod = paymentMethod,
    rawText = rawText,
    currencyCode = sanitizeCurrencyCode(currencyCode),
    discountAmountMinor = discountAmountMinor,
    roundOffMinor = roundOffMinor,
)

fun ReceiptDetails.toItemEntities(expenseId: Long = 0L): List<ReceiptItemEntity> =
    items.mapIndexed { index, item ->
        ReceiptItemEntity(
            expenseId = expenseId,
            name = item.name,
            quantity = item.quantity,
            amountMinor = item.amountMinor,
            position = index,
        )
    }
