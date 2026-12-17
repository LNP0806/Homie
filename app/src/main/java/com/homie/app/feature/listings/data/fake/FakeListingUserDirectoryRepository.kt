package com.homie.app.feature.listings.data.fake

import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.User
import com.homie.app.feature.listings.data.ListingUserDirectoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeListingUserDirectoryRepository @Inject constructor() : ListingUserDirectoryRepository {

    private val usersMap = FakeDataset.users.associateBy { it.uid }
    private val profilesMap = FakeDataset.lifestyleProfiles.associateBy { it.uid }

    override fun observeUsers(): Flow<Map<String, User>> = flowOf(usersMap)

    override fun observeLifestyleProfiles(): Flow<Map<String, LifestyleProfile>> = flowOf(profilesMap)
}
