package com.homie.app.feature.coliving.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.SharedExpense
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun observeExpenses(householdId: String): Flow<List<SharedExpense>>
    fun observeSettlements(householdId: String): Flow<List<Settlement>>

    suspend fun addExpense(
        householdId: String,
        title: String,
        category: String,
        amountVnd: Long,
        paidByUserId: String,
        splitType: String,
        sharesByUser: Map<String, Long>,
        receiptImageUrl: String?
    ): AppResult<SharedExpense>

    suspend fun deleteExpense(householdId: String, expenseId: String): AppResult<Unit>

    suspend fun recordSettlement(
        householdId: String,
        fromUserId: String,
        toUserId: String,
        amountVnd: Long
    ): AppResult<Settlement>
}
