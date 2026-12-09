package com.getdownandcode.snapspend.domain.repository

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.NewExpense
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun observeExpenses(): Flow<List<Expense>>
    fun observeExpense(id: Long): Flow<Expense?>
    suspend fun addExpense(expense: NewExpense): Long
}
