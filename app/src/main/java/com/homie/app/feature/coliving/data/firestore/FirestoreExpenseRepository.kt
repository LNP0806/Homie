package com.homie.app.feature.coliving.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.SharedExpense
import com.homie.app.feature.coliving.data.ExpenseRepository
import com.homie.app.feature.coliving.data.Settlement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class FirestoreExpenseRepository(
    private val db: FirebaseFirestore
) : ExpenseRepository {

    private fun expensesCol(householdId: String) =
        db.collection(FirestoreCollections.HOUSEHOLDS)
            .document(householdId)
            .collection(FirestoreCollections.EXPENSES)

    private fun settlementsCol(householdId: String) =
        db.collection(FirestoreCollections.HOUSEHOLDS)
            .document(householdId)
            .collection(FirestoreCollections.SETTLEMENTS)

    override fun observeExpenses(householdId: String): Flow<List<SharedExpense>> =
        expensesCol(householdId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .asFlow()

    override fun observeSettlements(householdId: String): Flow<List<Settlement>> =
        settlementsCol(householdId)
            .orderBy("settledAt", Query.Direction.DESCENDING)
            .asFlow()

    override suspend fun addExpense(
        householdId: String,
        title: String,
        category: String,
        amountVnd: Long,
        paidByUserId: String,
        splitType: String,
        sharesByUser: Map<String, Long>,
        receiptImageUrl: String?
    ): AppResult<SharedExpense> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return AppResult.Error("Tên khoản chi không được để trống")
        if (amountVnd <= 0L) return AppResult.Error("Số tiền phải lớn hơn 0")
        if (sharesByUser.values.sum() != amountVnd) {
            return AppResult.Error("Tổng số tiền chia chưa khớp số tiền khoản chi")
        }
        return firestoreCall {
            val doc = expensesCol(householdId).document()
            val created = SharedExpense(
                id = doc.id,
                householdId = householdId,
                title = cleanTitle,
                category = category,
                amountVnd = amountVnd,
                paidByUserId = paidByUserId,
                splitType = splitType,
                sharesByUser = sharesByUser,
                receiptImageUrl = receiptImageUrl,
                isSettled = false,
                createdAt = System.currentTimeMillis()
            )
            doc.set(created).await()
            created
        }
    }

    override suspend fun deleteExpense(householdId: String, expenseId: String): AppResult<Unit> =
        firestoreCall {
            expensesCol(householdId).document(expenseId).delete().await()
            Unit
        }

    override suspend fun recordSettlement(
        householdId: String,
        fromUserId: String,
        toUserId: String,
        amountVnd: Long
    ): AppResult<Settlement> {
        if (amountVnd <= 0L) return AppResult.Error("Số tiền thanh toán phải lớn hơn 0")
        if (fromUserId == toUserId) return AppResult.Error("Người trả và người nhận phải khác nhau")
        return firestoreCall {
            val doc = settlementsCol(householdId).document()
            val created = Settlement(
                id = doc.id,
                householdId = householdId,
                fromUserId = fromUserId,
                toUserId = toUserId,
                amountVnd = amountVnd,
                settledAt = System.currentTimeMillis()
            )
            doc.set(created).await()
            created
        }
    }
}
