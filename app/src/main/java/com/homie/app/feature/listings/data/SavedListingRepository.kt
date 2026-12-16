package com.homie.app.feature.listings.data

import com.homie.app.core.domain.AppResult
import com.homie.app.feature.listings.model.SavedListing
import kotlinx.coroutines.flow.Flow

interface SavedListingRepository {
    fun observeSavedListings(userId: String): Flow<List<SavedListing>>
    suspend fun toggleSave(userId: String, listingId: String): AppResult<Boolean>
    suspend fun updateNote(userId: String, listingId: String, note: String): AppResult<Unit>
    suspend fun removeSaved(userId: String, listingId: String): AppResult<Unit>
}
