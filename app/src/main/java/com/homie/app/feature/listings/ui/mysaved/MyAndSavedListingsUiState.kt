package com.homie.app.feature.listings.ui

import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.listings.model.ListingWithMeta

enum class MySavedMainTab { MY_LISTINGS, SAVED_LISTINGS }

data class MyAndSavedListingsUiState(
    val isLoading: Boolean = true,
    val selectedTab: MySavedMainTab = MySavedMainTab.MY_LISTINGS,
    val selectedStatusFilter: String = ListingStatus.ACTIVE,
    val myListings: List<ListingWithMeta> = emptyList(),
    val statusCounts: Map<String, Int> = emptyMap(),
    val savedListings: List<ListingWithMeta> = emptyList(),
    val errorMessage: String? = null,
    val userMessage: String? = null
) {
    val visibleMyListings: List<ListingWithMeta>
        get() = myListings.filter { it.listing.status == selectedStatusFilter }
}
