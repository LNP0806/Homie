package com.homie.app.feature.listings.data.firestore

import android.content.Context
import android.net.Uri
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.encodeImageUriToDataUrl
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
    private val storage: FirebaseStorage?,
    private val appContext: Context? = null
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
        val now = System.currentTimeMillis()
        val updated = listing.copy(
            aiScamFlagged = scamCheck.isFlagged,
            aiScamReason = scamCheck.summaryReason,
            updatedAt = now
        )
        ref.document(updated.id).update(
            mapOf(
                "type" to updated.type,
                "title" to updated.title,
                "description" to updated.description,
                "pricePerMonthVnd" to updated.pricePerMonthVnd,
                "depositVnd" to updated.depositVnd,
                "areaSqm" to updated.areaSqm,
                "roomType" to updated.roomType,
                "currentOccupants" to updated.currentOccupants,
                "maxOccupants" to updated.maxOccupants,
                "amenities" to updated.amenities,
                "imageUrls" to updated.imageUrls,
                "address" to updated.address,
                "district" to updated.district,
                "latitude" to updated.latitude,
                "longitude" to updated.longitude,
                "preferredGender" to updated.preferredGender,
                "minAge" to updated.minAge,
                "maxAge" to updated.maxAge,
                "status" to updated.status,
                "aiScamFlagged" to updated.aiScamFlagged,
                "aiScamReason" to updated.aiScamReason,
                "updatedAt" to updated.updatedAt
            )
        ).await()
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
            val capped = imageUris.take(10)
            val localCount = capped.count { !isRemoteOrInlineImage(it) }
            val inlineBudgetBytes = (550_000 / localCount.coerceAtLeast(1)).coerceIn(45_000, 120_000)
            val resolved = mutableListOf<String>()
            var storageBucketUnavailable = storage == null

            capped.forEachIndexed { index, rawUri ->
                if (isRemoteOrInlineImage(rawUri)) {
                    resolved += rawUri
                } else {
                    val uri = Uri.parse(rawUri)
                    var uploaded: String? = null
                    if (!storageBucketUnavailable && storage != null) {
                        try {
                            val fileRef = storage.reference.child("listings/$listingId/${index}_${UUID.randomUUID()}.jpg")
                            uploaded = fileRef.uploadImage(uri)
                        } catch (_: StorageException) {
                            // Spark-plan projects without a provisioned Cloud Storage bucket return 404;
                            // fall back to compressed inline data URLs so posting works seamlessly.
                            storageBucketUnavailable = true
                        }
                    }
                    resolved += uploaded ?: run {
                        val ctx = appContext ?: storage?.app?.applicationContext
                            ?: throw IllegalStateException("Chưa thể tải ảnh lên: dịch vụ lưu trữ ảnh chưa sẵn sàng")
                        encodeImageUriToDataUrl(
                            context = ctx,
                            rawUriOrUrl = uri.toString(),
                            maxDimensionPx = 640,
                            maxBytes = inlineBudgetBytes
                        )
                    }
                }
            }
            resolved
        }

    private fun isRemoteOrInlineImage(value: String): Boolean =
        value.startsWith("http://") || value.startsWith("https://") || value.startsWith("data:image/")
}
