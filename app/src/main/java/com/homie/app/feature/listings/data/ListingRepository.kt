package com.homie.app.feature.listings.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import kotlinx.coroutines.flow.Flow

interface ListingRepository {
    fun observeActiveListings(): Flow<List<Listing>>
    fun observeMyListings(userId: String): Flow<List<Listing>>
    fun observeListing(listingId: String): Flow<Listing?>

    suspend fun createListing(listing: Listing): AppResult<Listing>
    suspend fun updateListing(listing: Listing): AppResult<Listing>
    suspend fun updateListingStatus(listingId: String, status: String): AppResult<Unit>
    suspend fun renewListing(listingId: String): AppResult<Unit>
    suspend fun deleteListing(listingId: String): AppResult<Unit>
    suspend fun incrementViewCount(listingId: String): AppResult<Unit>
    suspend fun uploadListingImages(listingId: String, imageUris: List<String>): AppResult<List<String>>
}
