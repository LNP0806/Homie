package com.homie.app.feature.listings.data

import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.User
import kotlinx.coroutines.flow.Flow

/**
 * Read-only access to user & lifestyle profile documents required to compute compatibility
 * and render listing owner cards without coupling to Module 1 internals.
 */
interface ListingUserDirectoryRepository {
    fun observeUsers(): Flow<Map<String, User>>
    fun observeLifestyleProfiles(): Flow<Map<String, LifestyleProfile>>
}
