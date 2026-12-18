package com.homie.app.feature.listings.ui

import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.model.SavedFilter

data class SearchFilterUiState(
    val isLoading: Boolean = true,
    val criteria: ListingFilterCriteria = ListingFilterCriteria(),
    val savedFilters: List<SavedFilter> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val matchingResults: List<ListingWithMeta> = emptyList(),
    val errorMessage: String? = null,
    val userMessage: String? = null
)
