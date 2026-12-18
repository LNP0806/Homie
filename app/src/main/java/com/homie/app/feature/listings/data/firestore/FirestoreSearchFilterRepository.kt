package com.homie.app.feature.listings.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.listings.data.SearchFilterRepository
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.SavedFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await

class FirestoreSearchFilterRepository(
    private val firestore: FirebaseFirestore?
) : SearchFilterRepository {

    private val localHistory = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    private fun filtersRef() = firestore?.collection(FirestoreCollections.SAVED_FILTERS)

    override fun observeSavedFilters(userId: String): Flow<List<SavedFilter>> {
        val ref = filtersRef() ?: return flowOf(emptyList())
        return ref.whereEqualTo("userId", userId)
            .asFlow<SavedFilter>()
            .map { list -> list.sortedByDescending { it.createdAt } }
    }

    override fun observeSearchHistory(userId: String): Flow<List<String>> =
        localHistory.map { it[userId].orEmpty() }

    override suspend fun saveFilter(
        userId: String,
        name: String,
        criteria: ListingFilterCriteria
    ): AppResult<SavedFilter> = firestoreCall {
        val ref = requireNotNull(filtersRef()) { "Firestore chưa được cấu hình" }
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Vui lòng nhập tên bộ lọc" }
        val doc = ref.document()
        val payload = criteria.toSavedFilter(
            id = doc.id,
            userId = userId,
            name = trimmed,
            createdAt = System.currentTimeMillis()
        )
        doc.set(payload).await()
        payload
    }

    override suspend fun deleteFilter(filterId: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(filtersRef()) { "Firestore chưa được cấu hình" }
        ref.document(filterId).delete().await()
    }

    override suspend fun recordSearchKeyword(userId: String, keyword: String): AppResult<Unit> {
        val normalized = keyword.trim()
        if (normalized.isEmpty()) return AppResult.Success(Unit)
        localHistory.update { map ->
            val current = map[userId].orEmpty()
                .filterNot { it.equals(normalized, ignoreCase = true) }
            map + (userId to (listOf(normalized) + current).take(10))
        }
        return AppResult.Success(Unit)
    }

    override suspend fun clearSearchHistory(userId: String): AppResult<Unit> {
        localHistory.update { map -> map + (userId to emptyList()) }
        return AppResult.Success(Unit)
    }
}
