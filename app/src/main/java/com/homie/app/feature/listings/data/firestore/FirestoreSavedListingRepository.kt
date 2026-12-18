package com.homie.app.feature.listings.data.firestore

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.listings.data.SavedListingRepository
import com.homie.app.feature.listings.model.SavedListing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSavedListingRepository(
    private val firestore: FirebaseFirestore?
) : SavedListingRepository {

    private fun savedRef() = firestore?.collection(FirestoreCollections.SAVED_LISTINGS)
    private fun listingsRef() = firestore?.collection(FirestoreCollections.LISTINGS)

    override fun observeSavedListings(userId: String): Flow<List<SavedListing>> {
        val ref = savedRef() ?: return flowOf(emptyList())
        return ref.whereEqualTo("userId", userId)
            .asFlow<SavedListing>()
            .map { list -> list.sortedByDescending { it.savedAt } }
    }

    override suspend fun toggleSave(userId: String, listingId: String): AppResult<Boolean> = firestoreCall {
        val ref = requireNotNull(savedRef()) { "Firestore chưa được cấu hình" }
        val docId = "${userId}_$listingId"
        val doc = ref.document(docId)
        val snapshot = doc.get().await()
        if (snapshot.exists()) {
            doc.delete().await()
            runCatching {
                listingsRef()?.document(listingId)?.update("saveCount", FieldValue.increment(-1))?.await()
            }
            false
        } else {
            val payload = SavedListing(
                id = docId,
                userId = userId,
                listingId = listingId,
                note = "",
                savedAt = System.currentTimeMillis()
            )
            doc.set(payload).await()
            runCatching {
                listingsRef()?.document(listingId)?.update("saveCount", FieldValue.increment(1))?.await()
            }
            true
        }
    }

    override suspend fun updateNote(userId: String, listingId: String, note: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(savedRef()) { "Firestore chưa được cấu hình" }
        ref.document("${userId}_$listingId")
            .update("note", note.trim())
            .await()
    }

    override suspend fun removeSaved(userId: String, listingId: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(savedRef()) { "Firestore chưa được cấu hình" }
        val doc = ref.document("${userId}_$listingId")
        val existed = doc.get().await().exists()
        doc.delete().await()
        if (existed) {
            runCatching {
                listingsRef()?.document(listingId)?.update("saveCount", FieldValue.increment(-1))?.await()
            }
        }
    }
}
