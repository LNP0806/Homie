package com.homie.app.feature.listings.ui

import com.homie.app.feature.listings.model.ListingWithMeta

data class ListingDetailUiState(
    val isLoading: Boolean = true,
    val item: ListingWithMeta? = null,
    val similarListings: List<ListingWithMeta> = emptyList(),
    val anchorName: String = "",
    val estimatedMonthlyPerPersonVnd: Long = 0L,
    val errorMessage: String? = null,
    val userMessage: String? = null,
    val currentUserId: String? = null
)
