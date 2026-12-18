package com.homie.app.feature.listings.data.firestore

import android.net.Uri
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.domain.ScamHeuristicDetector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreListingRepository(
    private val firestore: FirebaseFirestore?,
    private val storage: FirebaseStorage?
) : ListingRepository {

    private fun listingsRef() = firestore?.collection(FirestoreCollections.LISTINGS)

    override fun observeActiveListings(): Flow<List<Listing>> {
        val ref = listingsRef() ?: return flowOf(emptyList())
        return ref
            .whereEqualTo("status", ListingStatus.ACTIVE)
            .asFlow<Listing>()
            .map { list -> list.sortedByDescending { it.updatedAt } }
    }

    override fun observeMyListings(userId: String): Flow<List<Listing>> {
        val ref = listingsRef() ?: return flowOf(emptyList())
        return ref
            .whereEqualTo("ownerId", userId)
            .asFlow<Listing>()
            .map { list -> list.sortedByDescending { it.updatedAt } }
    }

    override fun observeListing(listingId: String): Flow<Listing?> {
        val ref = listingsRef() ?: return flowOf(null)
        return ref.document(listingId).asFlow<Listing>()
    }

    override suspend fun createListing(listing: Listing): AppResult<Listing> = firestoreCall {
        val ref = requireNotNull(listingsRef()) { "Firestore chưa được cấu hình" }
        val docRef = if (listing.id.isBlank()) ref.document() else ref.document(listing.id)
        val now = System.currentTimeMillis()
        val scamCheck = ScamHeuristicDetector.evaluate(listing)
        val payload = listing.copy(
            id = docRef.id,
            aiScamFlagged = listing.aiScamFlagged || scamCheck.isFlagged,
            aiScamReason = listing.aiScamReason.ifBlank { scamCheck.summaryReason },
            createdAt = now,
            updatedAt = now
        )
        docRef.set(payload).await()
        payload
    }

    override suspend fun updateListing(listing: Listing): AppResult<Listing> = firestoreCall {
        val ref = requireNotNull(listingsRef()) { "Firestore chưa được cấu hình" }
        require(listing.id.isNotBlank()) { "Thiếu mã tin đăng" }
        val scamCheck = ScamHeuristicDetector.evaluate(listing)
        val updated = listing.copy(
            aiScamFlagged = scamCheck.isFlagged,
            aiScamReason = scamCheck.summaryReason,
            updatedAt = System.currentTimeMillis()
        )
        ref.document(updated.id).set(updated).await()
        updated
    }

    override suspend fun updateListingStatus(listingId: String, status: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(listingsRef()) { "Firestore chưa được cấu hình" }
        ref.document(listingId)
            .update(mapOf("status" to status, "updatedAt" to System.currentTimeMillis()))
            .await()
    }

    override suspend fun renewListing(listingId: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(listingsRef()) { "Firestore chưa được cấu hình" }
        ref.document(listingId)
            .update(
                mapOf(
                    "status" to ListingStatus.ACTIVE,
                    "updatedAt" to System.currentTimeMillis()
                )
            )
            .await()
    }

    override suspend fun deleteListing(listingId: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(listingsRef()) { "Firestore chưa được cấu hình" }
        ref.document(listingId).delete().await()
    }

    override suspend fun incrementViewCount(listingId: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(listingsRef()) { "Firestore chưa được cấu hình" }
        ref.document(listingId).update("viewCount", FieldValue.increment(1)).await()
    }

    override suspend fun uploadListingImages(listingId: String, imageUris: List<String>): AppResult<List<String>> =
        firestoreCall {
            val resolved = mutableListOf<String>()
            // Storage is touched only when a local file must be uploaded, so posting without images never needs a bucket.
            val storageRef by lazy {
                try {
                    checkNotNull(storage) { "storage unavailable" }.reference
                } catch (e: IllegalStateException) {
                    throw IllegalStateException("Chưa thể tải ảnh lên: dịch vụ lưu trữ ảnh chưa sẵn sàng", e)
                }
            }
            imageUris.take(10).forEachIndexed { index, rawUri ->
                if (rawUri.startsWith("http://") || rawUri.startsWith("https://")) {
                    resolved += rawUri
                } else {
                    val fileRef = storageRef.child("listings/$listingId/${index}_${UUID.randomUUID()}.jpg")
                    fileRef.putFile(Uri.parse(rawUri)).await()
                    resolved += fileRef.downloadUrl.await().toString()
                }
            }
            resolved
        }
}
