package com.homie.app.feature.listings.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.listings.data.SearchFilterRepository
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.SavedFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeSearchFilterRepository internal constructor(
    private val clock: () -> Long
) : SearchFilterRepository {

    @Inject
    constructor() : this({ System.currentTimeMillis() })

    private val filtersState = MutableStateFlow(FakeListingsSeed.savedFilters)
    private val historyState = MutableStateFlow(mapOf(DEMO_USER_ID to FakeListingsSeed.searchHistory))

    override fun observeSavedFilters(userId: String): Flow<List<SavedFilter>> =
        filtersState.map { list ->
            list.filter { it.userId == userId }
                .sortedByDescending { it.createdAt }
        }

    override fun observeSearchHistory(userId: String): Flow<List<String>> =
        historyState.map { it[userId].orEmpty() }

    override suspend fun saveFilter(
        userId: String,
        name: String,
        criteria: ListingFilterCriteria
    ): AppResult<SavedFilter> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return AppResult.Error("Vui lòng nhập tên bộ lọc")

        val saved = criteria.toSavedFilter(
            id = "filter_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            name = trimmed,
            createdAt = clock()
        )
        filtersState.update { listOf(saved) + it }
        return AppResult.Success(saved)
    }

    override suspend fun deleteFilter(filterId: String): AppResult<Unit> {
        filtersState.update { list -> list.filterNot { it.id == filterId } }
        return AppResult.Success(Unit)
    }

    override suspend fun recordSearchKeyword(userId: String, keyword: String): AppResult<Unit> {
        val normalized = keyword.trim()
        if (normalized.isEmpty()) return AppResult.Success(Unit)
        historyState.update { map ->
            val current = map[userId].orEmpty()
                .filterNot { it.equals(normalized, ignoreCase = true) }
            val updated = (listOf(normalized) + current).take(MAX_HISTORY_ITEMS)
            map + (userId to updated)
        }
        return AppResult.Success(Unit)
    }

    override suspend fun clearSearchHistory(userId: String): AppResult<Unit> {
        historyState.update { map -> map + (userId to emptyList()) }
        return AppResult.Success(Unit)
    }

    private companion object {
        const val MAX_HISTORY_ITEMS = 10
    }
}
