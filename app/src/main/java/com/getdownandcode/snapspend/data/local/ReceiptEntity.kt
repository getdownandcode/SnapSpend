package com.getdownandcode.snapspend.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "receipts",
    foreignKeys = [
        ForeignKey(
            entity = ExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["expenseId"]),
        Index(value = ["transactionId"]),
        Index(value = ["orderNumber"]),
    ],
)
data class ReceiptEntity(
    @PrimaryKey
    val expenseId: Long,
    val totalAmountMinor: Long?,
    val subtotalAmountMinor: Long?,
    val taxAmountMinor: Long?,
    val tipAmountMinor: Long?,
    val transactionId: String?,
    val receiptNumber: String?,
    val paymentMethod: String?,
    val rawText: String,
    val currencyCode: String,
    val discountAmountMinor: Long? = null,
    val roundOffMinor: Long? = null,
    val merchantAddress: String? = null,
    val merchantPhone: String? = null,
    val merchantTaxId: String? = null,
    val orderNumber: String? = null,
    val tableNumber: String? = null,
    val cashier: String? = null,
    val serviceChargeMinor: Long? = null,
    val cardLast4: String? = null,
    val amountTenderedMinor: Long? = null,
    val changeGivenMinor: Long? = null,
)
