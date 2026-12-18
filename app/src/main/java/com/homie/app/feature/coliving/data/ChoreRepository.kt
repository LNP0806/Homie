package com.homie.app.feature.coliving.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Chore
import kotlinx.coroutines.flow.Flow

interface ChoreRepository {
    fun observeChores(householdId: String): Flow<List<Chore>>
    fun observeLogs(householdId: String): Flow<List<ChoreLog>>

    suspend fun createChore(
        householdId: String,
        title: String,
        dayOfWeek: Int,
        rotationOrder: List<String>
    ): AppResult<Chore>

    suspend fun deleteChore(householdId: String, choreId: String): AppResult<Unit>

    /**
     * Marks [choreId] completed by [completedByUserId], appends a [ChoreLog] with optional [proofImageUrl],
     * and rotates [Chore.assignedUserId] to the next member in [Chore.rotationOrder].
     */
    suspend fun completeChore(
        householdId: String,
        choreId: String,
        completedByUserId: String,
        proofImageUrl: String?
    ): AppResult<Chore>
}
