package com.homie.app.feature.coliving.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Chore
import com.homie.app.feature.coliving.data.ChoreLog
import com.homie.app.feature.coliving.data.ChoreRepository
import com.homie.app.feature.coliving.domain.ChoreRotator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class FirestoreChoreRepository(
    private val db: FirebaseFirestore
) : ChoreRepository {

    private fun choresCol(householdId: String) =
        db.collection(FirestoreCollections.HOUSEHOLDS)
            .document(householdId)
            .collection(FirestoreCollections.CHORES)

    private fun logsCol(householdId: String) =
        db.collection(FirestoreCollections.HOUSEHOLDS)
            .document(householdId)
            .collection(FirestoreCollections.CHORE_LOGS)

    override fun observeChores(householdId: String): Flow<List<Chore>> =
        choresCol(householdId)
            .orderBy("dayOfWeek", Query.Direction.ASCENDING)
            .asFlow()

    override fun observeLogs(householdId: String): Flow<List<ChoreLog>> =
        logsCol(householdId)
            .orderBy("completedAt", Query.Direction.DESCENDING)
            .asFlow()

    override suspend fun createChore(
        householdId: String,
        title: String,
        dayOfWeek: Int,
        rotationOrder: List<String>
    ): AppResult<Chore> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return AppResult.Error("Tên việc nhà không được để trống")
        if (dayOfWeek !in 1..7) return AppResult.Error("Ngày trong tuần phải từ 1 đến 7")
        val order = rotationOrder.distinct()
        if (order.isEmpty()) return AppResult.Error("Cần chọn ít nhất 1 thành viên luân phiên")

        return firestoreCall {
            val doc = choresCol(householdId).document()
            val created = Chore(
                id = doc.id,
                householdId = householdId,
                title = cleanTitle,
                assignedUserId = order.first(),
                rotationOrder = order,
                dayOfWeek = dayOfWeek,
                isCompleted = false,
                updatedAt = System.currentTimeMillis()
            )
            doc.set(created).await()
            created
        }
    }

    override suspend fun deleteChore(householdId: String, choreId: String): AppResult<Unit> =
        firestoreCall {
            choresCol(householdId).document(choreId).delete().await()
            Unit
        }

    override suspend fun completeChore(
        householdId: String,
        choreId: String,
        completedByUserId: String,
        proofImageUrl: String?
    ): AppResult<Chore> =
        firestoreCall {
            val choreDoc = choresCol(householdId).document(choreId)
            val logDoc = logsCol(householdId).document()
            db.runTransaction { tx ->
                val current = tx.get(choreDoc).toObject(Chore::class.java)
                    ?: throw IllegalStateException("Không tìm thấy việc nhà")
                val timestamp = System.currentTimeMillis()
                val nextUser = ChoreRotator.nextAssignee(current.assignedUserId, current.rotationOrder)
                val updated = current.copy(
                    assignedUserId = nextUser,
                    isCompleted = false,
                    proofImageUrl = proofImageUrl,
                    updatedAt = timestamp
                )
                val log = ChoreLog(
                    id = logDoc.id,
                    householdId = householdId,
                    choreId = current.id,
                    choreTitle = current.title,
                    completedByUserId = completedByUserId,
                    proofImageUrl = proofImageUrl,
                    completedAt = timestamp
                )
                tx.set(choreDoc, updated)
                tx.set(logDoc, log)
                updated
            }.await()
        }
}
