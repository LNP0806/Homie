package com.homie.app.feature.listings.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.User
import com.homie.app.feature.listings.data.ListingUserDirectoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class FirestoreListingUserDirectoryRepository(
    private val firestore: FirebaseFirestore?
) : ListingUserDirectoryRepository {

    override fun observeUsers(): Flow<Map<String, User>> {
        val ref = firestore?.collection(FirestoreCollections.USERS) ?: return flowOf(emptyMap())
        return ref.asFlow<User>().map { list -> list.associateBy { it.uid } }
    }

    override fun observeLifestyleProfiles(): Flow<Map<String, LifestyleProfile>> {
        val ref = firestore?.collection(FirestoreCollections.LIFESTYLE_PROFILES) ?: return flowOf(emptyMap())
        return ref.asFlow<LifestyleProfile>().map { list -> list.associateBy { it.uid } }
    }
}
