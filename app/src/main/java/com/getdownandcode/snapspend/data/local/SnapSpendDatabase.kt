package com.getdownandcode.snapspend.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        ExpenseEntity::class,
        ReceiptEntity::class,
        ReceiptItemEntity::class,
        TaxLineEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class SnapSpendDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
}
