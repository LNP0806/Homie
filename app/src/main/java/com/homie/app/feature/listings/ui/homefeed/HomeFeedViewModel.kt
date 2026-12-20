package com.homie.app.feature.listings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.ListingType
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.data.ListingUserDirectoryRepository
import com.homie.app.feature.listings.data.ListingsSessionBridge
import com.homie.app.feature.listings.data.SavedListingRepository
import com.homie.app.feature.listings.domain.ListingMetaEnricher
import com.homie.app.feature.listings.domain.ListingRanker
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.ui.common.NOT_SIGNED_IN_MESSAGE
import com.homie.app.feature.listings.ui.common.userIdFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
class HomeFeedViewModel @Inject constructor(
    private val session: SessionRepository,
    private val listingRepository: ListingRepository,
    private val savedListingRepository: SavedListingRepository,
    private val userDirectoryRepository: ListingUserDirectoryRepository,
    private val sessionBridge: ListingsSessionBridge
) : ViewModel() {

    private data class LocalControls(
        val selectedType: String = ListingType.HAS_ROOM,
        val quickPrice: QuickPriceFilter = QuickPriceFilter.ALL,
        val selectedDistrict: String? = null,
        val selectedGender: String = "any",
        val pageLimit: Int = PAGE_SIZE,
        val isRefreshing: Boolean = false,
        val userMessage: String? = null
    )

    private val controls = MutableStateFlow(LocalControls())
    private val reloadTrigger = MutableStateFlow(0)

    private fun observeListingsBundle() = combine(
        listingRepository.observeActiveListings(),
        userDirectoryRepository.observeUsers(),
        userDirectoryRepository.observeLifestyleProfiles()
    ) { listings, users, profiles ->
        Triple(listings, users, profiles)
    }

    val uiState: StateFlow<HomeFeedUiState> =
        combine(session.userIdFlow(), reloadTrigger) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(HomeFeedUiState(isLoading = false))
                } else {
                    combine(
                        observeListingsBundle(),
                        savedListingRepository.observeSavedListings(uid),
                        sessionBridge.activeFilter,
                        controls
                    ) { bundle, saved, activeFilter, local ->
                        val (listings, users, profiles) = bundle
                        val enriched = ListingMetaEnricher.enrichList(
                            listings = listings,
                            currentUserId = uid,
                            usersById = users,
                            profilesById = profiles,
                            savedListings = saved,
                            anchorLat = activeFilter.centerLat,
                            anchorLng = activeFilter.centerLng
                        )
                        val mergedCriteria = buildMergedCriteria(activeFilter, local)
                        val ranked = ListingRanker.filterAndRank(enriched, mergedCriteria)
                        val visible = ranked.take(local.pageLimit)

                        HomeFeedUiState(
                            isLoading = false,
                            isRefreshing = local.isRefreshing,
                            selectedType = local.selectedType,
                            quickPrice = local.quickPrice,
                            selectedDistrict = local.selectedDistrict,
                            selectedGender = local.selectedGender,
                            activeSortBy = activeFilter.sortBy,
                            hasAdvancedFilter = activeFilter.isAdvancedActive,
                            visibleItems = visible,
                            totalMatchedCount = ranked.size,
                            canLoadMore = visible.size < ranked.size,
                            userMessage = local.userMessage
                        )
                    }.catch { err ->
                        emit(
                            HomeFeedUiState(
                                isLoading = false,
                                errorMessage = err.message ?: "Không tải được bảng tin"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeFeedUiState())

    fun selectType(type: String) {
        controls.update { it.copy(selectedType = type, pageLimit = PAGE_SIZE) }
    }

    fun selectQuickPrice(priceFilter: QuickPriceFilter) {
        controls.update { it.copy(quickPrice = priceFilter, pageLimit = PAGE_SIZE) }
    }

    fun selectDistrict(district: String?) {
        controls.update { it.copy(selectedDistrict = district, pageLimit = PAGE_SIZE) }
    }

    fun selectGender(gender: String) {
        controls.update { it.copy(selectedGender = gender, pageLimit = PAGE_SIZE) }
    }

    fun clearAdvancedFilter() {
        sessionBridge.resetFilter()
        controls.update {
            it.copy(
                quickPrice = QuickPriceFilter.ALL,
                selectedDistrict = null,
                selectedGender = "any",
                pageLimit = PAGE_SIZE
            )
        }
    }

    fun loadMore() {
        controls.update { it.copy(pageLimit = it.pageLimit + PAGE_SIZE) }
    }

    fun refresh() {
        viewModelScope.launch {
            controls.update { it.copy(isRefreshing = true) }
            delay(300)
            reloadTrigger.update { it + 1 }
            controls.update { it.copy(isRefreshing = false, pageLimit = PAGE_SIZE) }
        }
    }

    fun prepareCreateNewListing() {
        sessionBridge.setEditingListing(null)
    }

    fun toggleSave(listingId: String) {
        val uid = session.currentUserIdOrNull()
        if (uid == null) {
            controls.update { it.copy(userMessage = NOT_SIGNED_IN_MESSAGE) }
            return
        }
        viewModelScope.launch {
            when (val res = savedListingRepository.toggleSave(uid, listingId)) {
                is AppResult.Success -> {
                    val msg = if (res.data) "Đã lưu tin vào danh sách" else "Đã bỏ lưu tin"
                    controls.update { it.copy(userMessage = msg) }
                }
                is AppResult.Error -> controls.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = controls.update { it.copy(userMessage = null) }

    fun retry() = reloadTrigger.update { it + 1 }

    private fun buildMergedCriteria(
        activeFilter: ListingFilterCriteria,
        local: LocalControls
    ): ListingFilterCriteria {
        val districts = when {
            local.selectedDistrict != null -> listOf(local.selectedDistrict)
            else -> activeFilter.districts
        }
        val minPrice = if (local.quickPrice != QuickPriceFilter.ALL) local.quickPrice.minVnd else activeFilter.minPriceVnd
        val maxPrice = if (local.quickPrice != QuickPriceFilter.ALL) local.quickPrice.maxVnd else activeFilter.maxPriceVnd
        val gender = if (local.selectedGender != "any") local.selectedGender else activeFilter.preferredGender
        return activeFilter.copy(
            type = local.selectedType,
            minPriceVnd = minPrice,
            maxPriceVnd = maxPrice,
            districts = districts,
            preferredGender = gender
        )
    }

    companion object {
        const val PAGE_SIZE = 6
    }
}
