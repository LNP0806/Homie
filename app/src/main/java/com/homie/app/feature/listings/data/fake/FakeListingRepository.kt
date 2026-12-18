package com.homie.app.feature.listings.data.fake

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.domain.ScamHeuristicDetector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeListingRepository internal constructor(
    private val clock: () -> Long
) : ListingRepository {

    @Inject
    constructor() : this({ System.currentTimeMillis() })

    private val listingsState = MutableStateFlow(FakeListingsSeed.listings)

    override fun observeActiveListings(): Flow<List<Listing>> =
        listingsState.map { list ->
            list.filter { it.status == ListingStatus.ACTIVE }
                .sortedByDescending { it.updatedAt }
        }

    override fun observeMyListings(userId: String): Flow<List<Listing>> =
        listingsState.map { list ->
            list.filter { it.ownerId == userId }
                .sortedByDescending { it.updatedAt }
        }

    override fun observeListing(listingId: String): Flow<Listing?> =
        listingsState.map { list -> list.firstOrNull { it.id == listingId } }

    override suspend fun createListing(listing: Listing): AppResult<Listing> {
        if (listing.ownerId.isBlank()) return AppResult.Error("Bạn cần đăng nhập để đăng tin")
        if (listing.title.isBlank()) return AppResult.Error("Vui lòng nhập tiêu đề tin")
        if (listing.pricePerMonthVnd <= 0L) return AppResult.Error("Giá thuê phải lớn hơn 0")

        val now = clock()
        val id = listing.id.ifBlank { "listing_${UUID.randomUUID().toString().take(8)}" }
        val scamCheck = ScamHeuristicDetector.evaluate(listing, listingsState.value)
        val created = listing.copy(
            id = id,
            aiScamFlagged = listing.aiScamFlagged || scamCheck.isFlagged,
            aiScamReason = listing.aiScamReason.ifBlank { scamCheck.summaryReason },
            createdAt = now,
            updatedAt = now
        )
        listingsState.update { listOf(created) + it }
        return AppResult.Success(created)
    }

    override suspend fun updateListing(listing: Listing): AppResult<Listing> {
        val existing = listingsState.value.firstOrNull { it.id == listing.id }
            ?: return AppResult.Error("Không tìm thấy tin đăng")
        if (listing.title.isBlank()) return AppResult.Error("Vui lòng nhập tiêu đề tin")
        if (listing.pricePerMonthVnd <= 0L) return AppResult.Error("Giá thuê phải lớn hơn 0")

        val scamCheck = ScamHeuristicDetector.evaluate(listing, listingsState.value)
        val updated = listing.copy(
            aiScamFlagged = scamCheck.isFlagged,
            aiScamReason = scamCheck.summaryReason,
            createdAt = existing.createdAt,
            updatedAt = clock()
        )
        listingsState.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
        return AppResult.Success(updated)
    }

    override suspend fun updateListingStatus(listingId: String, status: String): AppResult<Unit> {
        if (listingsState.value.none { it.id == listingId }) {
            return AppResult.Error("Không tìm thấy tin đăng")
        }
        val now = clock()
        listingsState.update { list ->
            list.map {
                if (it.id == listingId) it.copy(status = status, updatedAt = now) else it
            }
        }
        return AppResult.Success(Unit)
    }

    override suspend fun renewListing(listingId: String): AppResult<Unit> {
        if (listingsState.value.none { it.id == listingId }) {
            return AppResult.Error("Không tìm thấy tin đăng")
        }
        val now = clock()
        listingsState.update { list ->
            list.map {
                if (it.id == listingId) it.copy(status = ListingStatus.ACTIVE, updatedAt = now) else it
            }
        }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteListing(listingId: String): AppResult<Unit> {
        if (listingsState.value.none { it.id == listingId }) {
            return AppResult.Error("Không tìm thấy tin đăng")
        }
        listingsState.update { list -> list.filterNot { it.id == listingId } }
        return AppResult.Success(Unit)
    }

    override suspend fun incrementViewCount(listingId: String): AppResult<Unit> {
        listingsState.update { list ->
            list.map {
                if (it.id == listingId) it.copy(viewCount = it.viewCount + 1) else it
            }
        }
        return AppResult.Success(Unit)
    }

    override suspend fun uploadListingImages(listingId: String, imageUris: List<String>): AppResult<List<String>> =
        AppResult.Success(imageUris.take(10))

    internal fun adjustSaveCount(listingId: String, delta: Int) {
        listingsState.update { list ->
            list.map {
                if (it.id == listingId) it.copy(saveCount = (it.saveCount + delta).coerceAtLeast(0)) else it
            }
        }
    }
}
