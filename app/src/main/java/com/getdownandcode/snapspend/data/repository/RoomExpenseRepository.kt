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
            )
        } else {
            expenseDao.insert(expenseEntity)
        }
    }
}
