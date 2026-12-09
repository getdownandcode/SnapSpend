package com.getdownandcode.snapspend.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class ReceiptEntityWithItems(
    @Embedded val receipt: ReceiptEntity,
    @Relation(
        parentColumn = "expenseId",
        entityColumn = "expenseId",
    )
    val items: List<ReceiptItemEntity>,
)

data class ExpenseWithReceipt(
    @Embedded val expense: ExpenseEntity,
    @Relation(
        entity = ReceiptEntity::class,
        parentColumn = "id",
        entityColumn = "expenseId",
    )
    val receipt: ReceiptEntityWithItems?,
)
