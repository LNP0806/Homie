package com.homie.app.feature.listings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.data.ListingUserDirectoryRepository
import com.homie.app.feature.listings.data.ListingsSessionBridge
import com.homie.app.feature.listings.data.SavedListingRepository
import com.homie.app.feature.listings.data.SearchFilterRepository
import com.homie.app.feature.listings.domain.ListingMetaEnricher
import com.homie.app.feature.listings.domain.ListingRanker
import com.homie.app.feature.listings.model.HcmLandmark
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.SavedFilter
import com.homie.app.feature.listings.ui.common.NOT_SIGNED_IN_MESSAGE
import com.homie.app.feature.listings.ui.common.userIdFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchFilterViewModel @Inject constructor(
    private val session: SessionRepository,
    private val listingRepository: ListingRepository,
    private val savedListingRepository: SavedListingRepository,
    private val searchFilterRepository: SearchFilterRepository,
    private val userDirectoryRepository: ListingUserDirectoryRepository,
    private val sessionBridge: ListingsSessionBridge
) : ViewModel() {

    private val draftCriteria = MutableStateFlow(sessionBridge.activeFilter.value)
    private val userMessage = MutableStateFlow<String?>(null)
    private val reloadTrigger = MutableStateFlow(0)

    private fun observeDirectory() = combine(
        listingRepository.observeActiveListings(),
        userDirectoryRepository.observeUsers(),
        userDirectoryRepository.observeLifestyleProfiles()
    ) { listings, users, profiles -> Triple(listings, users, profiles) }

    val uiState: StateFlow<SearchFilterUiState> =
        combine(session.userIdFlow(), reloadTrigger) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(
                        SearchFilterUiState(
                            isLoading = false,
                            criteria = draftCriteria.value
                        )
                    )
                } else {
                    combine(
                        observeDirectory(),
                        savedListingRepository.observeSavedListings(uid),
                        searchFilterRepository.observeSavedFilters(uid),
                        searchFilterRepository.observeSearchHistory(uid),
                        draftCriteria,
                        userMessage
                    ) { array ->
                        @Suppress("UNCHECKED_CAST")
                        val bundle = array[0] as Triple<
                            List<com.homie.app.core.model.Listing>,
                            Map<String, com.homie.app.core.model.User>,
                            Map<String, com.homie.app.core.model.LifestyleProfile>
                            >
                        @Suppress("UNCHECKED_CAST")
                        val savedDocs = array[1] as List<com.homie.app.feature.listings.model.SavedListing>
                        @Suppress("UNCHECKED_CAST")
                        val filters = array[2] as List<SavedFilter>
                        @Suppress("UNCHECKED_CAST")
                        val history = array[3] as List<String>
                        val criteria = array[4] as ListingFilterCriteria
                        val msg = array[5] as String?

                        val enriched = ListingMetaEnricher.enrichList(
                            listings = bundle.first,
                            currentUserId = uid,
                            usersById = bundle.second,
                            profilesById = bundle.third,
                            savedListings = savedDocs,
                            anchorLat = criteria.centerLat,
                            anchorLng = criteria.centerLng
                        )
                        val matched = ListingRanker.filterAndRank(enriched, criteria)

                        SearchFilterUiState(
                            isLoading = false,
                            criteria = criteria,
                            savedFilters = filters,
                            searchHistory = history,
                            matchingResults = matched,
                            userMessage = msg
                        )
                    }.catch { err ->
                        emit(
                            SearchFilterUiState(
                                isLoading = false,
                                errorMessage = err.message ?: "Không tải được bộ lọc"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchFilterUiState())

    fun onKeywordChange(keyword: String) =
        draftCriteria.update { it.copy(keyword = keyword) }

    fun setPriceRange(minVnd: Long, maxVnd: Long) =
        draftCriteria.update { it.copy(minPriceVnd = minVnd, maxPriceVnd = maxVnd) }

    fun toggleDistrict(district: String) =
        draftCriteria.update { c ->
            val next = if (district in c.districts) c.districts - district else c.districts + district
            c.copy(districts = next)
        }

    fun toggleRoomType(roomType: String) =
        draftCriteria.update { c ->
            val next = if (roomType in c.roomTypes) c.roomTypes - roomType else c.roomTypes + roomType
            c.copy(roomTypes = next)
        }

    fun toggleAmenity(amenity: String) =
        draftCriteria.update { c ->
            val next = if (amenity in c.amenities) c.amenities - amenity else c.amenities + amenity
            c.copy(amenities = next)
        }

    fun setPreferredGender(gender: String) =
        draftCriteria.update { it.copy(preferredGender = gender) }

    fun setMinCompatibility(percent: Int) =
        draftCriteria.update { it.copy(minCompatibilityPercent = percent.coerceIn(0, 100)) }

    fun setSortBy(sortBy: String) =
        draftCriteria.update { it.copy(sortBy = sortBy) }

    fun setRadiusAnchor(landmark: HcmLandmark?, radiusKm: Double?) {
        draftCriteria.update {
            if (landmark == null || radiusKm == null) {
                it.copy(centerLat = null, centerLng = null, centerLabel = "", radiusKm = null)
            } else {
                it.copy(
                    centerLat = landmark.latitude,
                    centerLng = landmark.longitude,
                    centerLabel = landmark.name,
                    radiusKm = radiusKm
                )
            }
        }
    }

    fun applySavedFilter(filter: SavedFilter) {
        draftCriteria.value = filter.toCriteria()
        userMessage.value = "Đã áp dụng bộ lọc \"${filter.name}\""
    }

    fun saveCurrentFilter(name: String) {
        val uid = session.currentUserIdOrNull()
        if (uid == null) {
            userMessage.value = NOT_SIGNED_IN_MESSAGE
            return
        }
        viewModelScope.launch {
            when (val res = searchFilterRepository.saveFilter(uid, name, draftCriteria.value)) {
                is AppResult.Success -> userMessage.value = "Đã lưu bộ lọc \"${res.data.name}\""
                is AppResult.Error -> userMessage.value = res.message
                AppResult.Loading -> Unit
            }
        }
    }

    fun deleteSavedFilter(filterId: String) {
        viewModelScope.launch {
            when (val res = searchFilterRepository.deleteFilter(filterId)) {
                is AppResult.Success -> userMessage.value = "Đã xóa bộ lọc"
                is AppResult.Error -> userMessage.value = res.message
                AppResult.Loading -> Unit
            }
        }
    }

    fun clearSearchHistory() {
        val uid = session.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            searchFilterRepository.clearSearchHistory(uid)
        }
    }

    /** Replaces the whole draft filter at once (used by the chat autopilot's room search). */
    fun applyCriteria(criteria: ListingFilterCriteria) {
        draftCriteria.value = criteria
    }

    fun resetCriteria() {
        draftCriteria.value = ListingFilterCriteria()
        sessionBridge.resetFilter()
    }

    fun commitFilterToSession() {
        val criteria = draftCriteria.value
        sessionBridge.applyFilter(criteria)
        val uid = session.currentUserIdOrNull()
        if (uid != null && criteria.keyword.isNotBlank()) {
            viewModelScope.launch {
                searchFilterRepository.recordSearchKeyword(uid, criteria.keyword)
            }
        }
    }

    fun onMessageShown() {
        userMessage.value = null
    }

    fun retry() = reloadTrigger.update { it + 1 }
}
