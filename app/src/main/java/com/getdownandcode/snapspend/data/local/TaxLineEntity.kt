package com.getdownandcode.snapspend.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tax_lines",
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
data class TaxLineEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val expenseId: Long,
    val name: String,
    val rateBasisPoints: Int?,
    val amountMinor: Long,
    val position: Int,
)
