package com.homie.app.feature.coliving.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Household
import com.homie.app.core.model.User
import kotlinx.coroutines.flow.Flow

data class HouseholdSnapshot(
    val household: Household,
    val members: List<User>,
    val invitableUsers: List<User>,
    val notes: List<HouseholdNote>,
    val shoppingItems: List<ShoppingItem>,
    val polls: List<HouseholdPoll>
)

interface HouseholdRepository {
    /** Active household for [userId], or null if the user has left all households. */
    fun observeHousehold(userId: String): Flow<HouseholdSnapshot?>

    suspend fun updateInfo(
        householdId: String,
        name: String,
        address: String,
        landlordContact: String,
        rentDueDay: Int
    ): AppResult<Unit>

    suspend fun addRule(householdId: String, rule: String): AppResult<Unit>
    suspend fun removeRule(householdId: String, rule: String): AppResult<Unit>

    suspend fun addNote(householdId: String, authorId: String, content: String): AppResult<Unit>
    suspend fun deleteNote(householdId: String, noteId: String): AppResult<Unit>

    suspend fun addShoppingItem(householdId: String, userId: String, name: String, quantity: String): AppResult<Unit>
    suspend fun toggleShoppingItem(householdId: String, itemId: String): AppResult<Unit>
    suspend fun deleteShoppingItem(householdId: String, itemId: String): AppResult<Unit>

    suspend fun createPoll(householdId: String, question: String, options: List<String>): AppResult<Unit>
    suspend fun votePoll(householdId: String, pollId: String, userId: String, optionIndex: Int): AppResult<Unit>

    suspend fun inviteMember(householdId: String, memberId: String): AppResult<Unit>
    suspend fun leaveHousehold(householdId: String, userId: String): AppResult<Unit>
}
