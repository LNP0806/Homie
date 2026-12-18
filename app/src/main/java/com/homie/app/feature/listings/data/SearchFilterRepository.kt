package com.homie.app.feature.listings.data

import com.homie.app.core.domain.AppResult
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.SavedFilter
import kotlinx.coroutines.flow.Flow

interface SearchFilterRepository {
    fun observeSavedFilters(userId: String): Flow<List<SavedFilter>>
    fun observeSearchHistory(userId: String): Flow<List<String>>

    suspend fun saveFilter(userId: String, name: String, criteria: ListingFilterCriteria): AppResult<SavedFilter>
    suspend fun deleteFilter(filterId: String): AppResult<Unit>
    suspend fun recordSearchKeyword(userId: String, keyword: String): AppResult<Unit>
    suspend fun clearSearchHistory(userId: String): AppResult<Unit>
}
