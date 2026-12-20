package com.homie.app.feature.coliving.data.firestore

import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Household
import com.homie.app.core.model.User
import com.homie.app.feature.coliving.data.HouseholdNote
import com.homie.app.feature.coliving.data.HouseholdPoll
import com.homie.app.feature.coliving.data.HouseholdRepository
import com.homie.app.feature.coliving.data.HouseholdSnapshot
import com.homie.app.feature.coliving.data.ShoppingItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

private const val POLLS_SUBCOLLECTION = "polls"

@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreHouseholdRepository(
    private val db: FirebaseFirestore
) : HouseholdRepository {

    private fun householdRef(householdId: String) =
        db.collection(FirestoreCollections.HOUSEHOLDS).document(householdId)

    override fun observeHousehold(userId: String): Flow<HouseholdSnapshot?> =
        db.collection(FirestoreCollections.HOUSEHOLDS)
            .whereArrayContains("memberIds", userId)
            .limit(1)
            .asFlow<Household>()
            .flatMapLatest { list ->
                val household = list.firstOrNull() ?: return@flatMapLatest flowOf(null)
                val ref = householdRef(household.id)
                val notesFlow = ref.collection(FirestoreCollections.NOTES)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .asFlow<HouseholdNote>()
                val shoppingFlow = ref.collection(FirestoreCollections.SHOPPING_ITEMS)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .asFlow<ShoppingItem>()
                val pollsFlow = ref.collection(POLLS_SUBCOLLECTION)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .asFlow<HouseholdPoll>()
                val usersFlow = db.collection(FirestoreCollections.USERS)
                    .limit(50)
                    .asFlow<User>()

                combine(notesFlow, shoppingFlow, pollsFlow, usersFlow) { notes, shopping, polls, users ->
                    val members = household.memberIds.mapNotNull { uid -> users.firstOrNull { it.uid == uid } }
                    val invitable = users.filter { it.uid !in household.memberIds }
                    HouseholdSnapshot(
                        household = household,
                        members = members,
                        invitableUsers = invitable,
                        notes = notes,
                        shoppingItems = shopping.sortedWith(
                            compareBy<ShoppingItem> { it.isChecked }.thenByDescending { it.createdAt }
                        ),
                        polls = polls
                    )
                }
            }

    override suspend fun updateInfo(
        householdId: String,
        name: String,
        address: String,
        landlordContact: String,
        rentDueDay: Int
    ): AppResult<Unit> {
        val cleanName = name.trim()
        val cleanAddress = address.trim()
        if (cleanName.isEmpty()) return AppResult.Error("Tên phòng không được để trống")
        if (cleanAddress.isEmpty()) return AppResult.Error("Địa chỉ không được để trống")
        if (rentDueDay !in 1..31) return AppResult.Error("Ngày đóng tiền phải từ 1 đến 31")
        return firestoreCall {
            householdRef(householdId).update(
                mapOf(
                    "name" to cleanName,
                    "address" to cleanAddress,
                    "landlordContact" to landlordContact.trim(),
                    "rentDueDay" to rentDueDay
                )
            ).await()
            Unit
        }
    }

    override suspend fun addRule(householdId: String, rule: String): AppResult<Unit> {
        val clean = rule.trim()
        if (clean.isEmpty()) return AppResult.Error("Nội quy không được để trống")
        return firestoreCall {
            householdRef(householdId).update("pinnedRules", FieldValue.arrayUnion(clean)).await()
            Unit
        }
    }

    override suspend fun removeRule(householdId: String, rule: String): AppResult<Unit> =
        firestoreCall {
            householdRef(householdId).update("pinnedRules", FieldValue.arrayRemove(rule)).await()
            Unit
        }

    override suspend fun addNote(householdId: String, authorId: String, content: String): AppResult<Unit> {
        val clean = content.trim()
        if (clean.isEmpty()) return AppResult.Error("Nội dung ghi chú không được để trống")
        return firestoreCall {
            val doc = householdRef(householdId).collection(FirestoreCollections.NOTES).document()
            val note = HouseholdNote(
                id = doc.id,
                householdId = householdId,
                authorId = authorId,
                content = clean,
                createdAt = System.currentTimeMillis()
            )
            doc.set(note).await()
            Unit
        }
    }

    override suspend fun deleteNote(householdId: String, noteId: String): AppResult<Unit> =
        firestoreCall {
            householdRef(householdId).collection(FirestoreCollections.NOTES).document(noteId).delete().await()
            Unit
        }

    override suspend fun addShoppingItem(
        householdId: String,
        userId: String,
        name: String,
        quantity: String
    ): AppResult<Unit> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return AppResult.Error("Tên món đồ không được để trống")
        return firestoreCall {
            val doc = householdRef(householdId).collection(FirestoreCollections.SHOPPING_ITEMS).document()
            val item = ShoppingItem(
                id = doc.id,
                householdId = householdId,
                name = cleanName,
                quantity = quantity.trim().ifEmpty { "1" },
                isChecked = false,
                addedByUserId = userId,
                createdAt = System.currentTimeMillis()
            )
            doc.set(item).await()
            Unit
        }
    }

    override suspend fun toggleShoppingItem(householdId: String, itemId: String): AppResult<Unit> =
        firestoreCall {
            val doc = householdRef(householdId).collection(FirestoreCollections.SHOPPING_ITEMS).document(itemId)
            db.runTransaction { tx ->
                val current = tx.get(doc).getBoolean("isChecked") ?: false
                tx.update(doc, "isChecked", !current)
            }.await()
            Unit
        }

    override suspend fun deleteShoppingItem(householdId: String, itemId: String): AppResult<Unit> =
        firestoreCall {
            householdRef(householdId).collection(FirestoreCollections.SHOPPING_ITEMS).document(itemId).delete().await()
            Unit
        }

    override suspend fun createPoll(householdId: String, question: String, options: List<String>): AppResult<Unit> {
        val cleanQ = question.trim()
        val cleanOpts = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanQ.isEmpty()) return AppResult.Error("Câu hỏi bình chọn không được để trống")
        if (cleanOpts.size < 2) return AppResult.Error("Cần ít nhất 2 phương án bình chọn")
        return firestoreCall {
            val doc = householdRef(householdId).collection(POLLS_SUBCOLLECTION).document()
            val poll = HouseholdPoll(
                id = doc.id,
                householdId = householdId,
                question = cleanQ,
                options = cleanOpts,
                createdAt = System.currentTimeMillis()
            )
            doc.set(poll).await()
            Unit
        }
    }

    override suspend fun votePoll(
        householdId: String,
        pollId: String,
        userId: String,
        optionIndex: Int
    ): AppResult<Unit> =
        firestoreCall {
            householdRef(householdId)
                .collection(POLLS_SUBCOLLECTION)
                .document(pollId)
                .update(FieldPath.of("votesByUser", userId), optionIndex)
                .await()
            Unit
        }

    override suspend fun inviteMember(householdId: String, memberId: String): AppResult<Unit> =
        firestoreCall {
            householdRef(householdId).update("memberIds", FieldValue.arrayUnion(memberId)).await()
            Unit
        }

    override suspend fun leaveHousehold(householdId: String, userId: String): AppResult<Unit> =
        firestoreCall {
            householdRef(householdId).update("memberIds", FieldValue.arrayRemove(userId)).await()
            Unit
        }
}
