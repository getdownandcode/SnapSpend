package com.getdownandcode.snapspend.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "receipt_items",
    foreignKeys = [
        ForeignKey(
            entity = ExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["expenseId"])],
)
data class ReceiptItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val expenseId: Long,
    val description: String,
    val quantityMilli: Long?,
    val unitPriceMinor: Long?,
    val lineTotalMinor: Long,
    val discountMinor: Long?,
    val position: Int,
)
