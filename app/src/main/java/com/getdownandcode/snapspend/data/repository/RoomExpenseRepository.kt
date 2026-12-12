package com.getdownandcode.snapspend.data.repository

import com.getdownandcode.snapspend.data.local.ExpenseDao
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomExpenseRepository @Inject constructor(
    private val expenseDao: ExpenseDao,
) : ExpenseRepository {
    override fun observeExpenses(): Flow<List<Expense>> =
        expenseDao.observeAllWithReceipts().map { rows ->
            rows.map { it.toDomain() }
        }

    override fun observeExpense(id: Long): Flow<Expense?> =
        expenseDao.observeById(id).map { it?.toDomain() }

    override suspend fun addExpense(expense: NewExpense): Long {
        val expenseEntity = expense.toEntity(createdAtEpochMillis = Instant.now().toEpochMilli())
        val receipt = expense.receipt
        return if (receipt != null) {
            expenseDao.insertWithReceipt(
                expense = expenseEntity,
                receipt = receipt.toEntity(),
                items = receipt.toItemEntities(),
                taxLines = receipt.toTaxLineEntities(),
            )
        } else {
            expenseDao.insert(expenseEntity)
        }
    }

    override suspend fun updateExpense(expense: Expense) {
        val createdAtEpochMillis = expenseDao.createdAtById(expense.id) ?: Instant.now().toEpochMilli()
        val expenseEntity = expense.toEntity(createdAtEpochMillis = createdAtEpochMillis)
        val receiptEntity = expense.receipt
            ?.copy(totalAmountMinor = expense.amountMinor)
            ?.toEntity(expenseId = expense.id)
        expenseDao.updateWithReceipt(
            expense = expenseEntity,
            receipt = receiptEntity,
        )
    }

    override suspend fun deleteExpense(id: Long) {
        expenseDao.deleteById(id)
    }
}
