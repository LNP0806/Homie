package com.homie.app.feature.listings.data

import com.homie.app.feature.listings.model.ListingFilterCriteria
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-module state bridge allowing Listings screens to pass filter criteria,
 * editing target, or report target without changing HomieRoutes / HomieNavHost.
 */
@Singleton
class ListingsSessionBridge @Inject constructor() {

    private val _activeFilter = MutableStateFlow(ListingFilterCriteria())
    val activeFilter: StateFlow<ListingFilterCriteria> = _activeFilter.asStateFlow()

    private val _editingListingId = MutableStateFlow<String?>(null)
    val editingListingId: StateFlow<String?> = _editingListingId.asStateFlow()

    private val _reportingListingId = MutableStateFlow<String?>(null)
    val reportingListingId: StateFlow<String?> = _reportingListingId.asStateFlow()

    fun applyFilter(criteria: ListingFilterCriteria) {
        _activeFilter.value = criteria
    }

    fun resetFilter() {
        _activeFilter.value = ListingFilterCriteria()
    }

    fun setEditingListing(listingId: String?) {
        _editingListingId.value = listingId
    }

    fun consumeEditingListingId(): String? {
        val id = _editingListingId.value
        _editingListingId.value = null
        return id
    }

    fun setReportingListing(listingId: String?) {
        _reportingListingId.value = listingId
    }

    fun consumeReportingListingId(): String? {
        val id = _reportingListingId.value
        _reportingListingId.value = null
        return id
    }
}
