package com.homie.app.feature.listings.ui

import com.homie.app.core.model.ListingType
import com.homie.app.feature.listings.model.ListingSortBy
import com.homie.app.feature.listings.model.ListingWithMeta

enum class QuickPriceFilter(val label: String, val minVnd: Long, val maxVnd: Long) {
    ALL("Tất cả giá", 0L, Long.MAX_VALUE),
    UNDER_3M("< 3 triệu", 0L, 2_999_999L),
    BETWEEN_3_5M("3 - 5 triệu", 3_000_000L, 5_000_000L),
    OVER_5M("> 5 triệu", 5_000_001L, Long.MAX_VALUE)
}

data class HomeFeedUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val selectedType: String = ListingType.HAS_ROOM,
    val quickPrice: QuickPriceFilter = QuickPriceFilter.ALL,
    val selectedDistrict: String? = null,
    val selectedGender: String = "any",
    val activeSortBy: String = ListingSortBy.RECOMMENDED,
    val hasAdvancedFilter: Boolean = false,
    val visibleItems: List<ListingWithMeta> = emptyList(),
    val totalMatchedCount: Int = 0,
    val canLoadMore: Boolean = false,
    val errorMessage: String? = null,
    val userMessage: String? = null
)
