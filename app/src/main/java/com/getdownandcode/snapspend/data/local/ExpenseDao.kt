package com.getdownandcode.snapspend.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY occurredAtEpochMillis DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Transaction
    @Query("SELECT * FROM expenses ORDER BY occurredAtEpochMillis DESC, id DESC")
    fun observeAllWithReceipts(): Flow<List<ExpenseWithReceipt>>

    @Transaction
    @Query("SELECT * FROM expenses WHERE id = :id")
    fun observeById(id: Long): Flow<ExpenseWithReceipt?>

    @Insert
    suspend fun insert(entity: ExpenseEntity): Long

    @Insert
    suspend fun insertReceipt(receipt: ReceiptEntity)

    @Insert
    suspend fun insertReceiptItems(items: List<ReceiptItemEntity>)

    @Insert
    suspend fun insertReceiptTaxLines(taxLines: List<TaxLineEntity>)

    @Transaction
    suspend fun insertWithReceipt(
        expense: ExpenseEntity,
        receipt: ReceiptEntity?,
        items: List<ReceiptItemEntity>,
        taxLines: List<TaxLineEntity>,
    ): Long {
        val expenseId = insert(expense)
        if (receipt != null) {
            insertReceipt(receipt.copy(expenseId = expenseId))
            if (items.isNotEmpty()) {
                insertReceiptItems(items.map { it.copy(expenseId = expenseId) })
            }
            if (taxLines.isNotEmpty()) {
                insertReceiptTaxLines(taxLines.map { it.copy(expenseId = expenseId) })
            }
        }
        return expenseId
    }

    @Update
    suspend fun update(entity: ExpenseEntity)

    @Update
    suspend fun updateReceipt(entity: ReceiptEntity)

    @Query("SELECT createdAtEpochMillis FROM expenses WHERE id = :id")
    suspend fun createdAtById(id: Long): Long?

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Transaction
    suspend fun updateWithReceipt(
        expense: ExpenseEntity,
        receipt: ReceiptEntity?,
    ) {
        update(expense)
        if (receipt != null) {
            updateReceipt(receipt)
        }
    }
}
