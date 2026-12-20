package com.homie.app.feature.listings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.data.ListingUserDirectoryRepository
import com.homie.app.feature.listings.data.ListingsSessionBridge
import com.homie.app.feature.listings.data.SavedListingRepository
import com.homie.app.feature.listings.domain.GeoUtils
import com.homie.app.feature.listings.domain.ListingMetaEnricher
import com.homie.app.feature.listings.domain.ListingRanker
import com.homie.app.feature.listings.model.HcmLandmark
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta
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
class MapViewViewModel @Inject constructor(
    private val session: SessionRepository,
    private val listingRepository: ListingRepository,
    private val savedListingRepository: SavedListingRepository,
    private val userDirectoryRepository: ListingUserDirectoryRepository,
    private val sessionBridge: ListingsSessionBridge
) : ViewModel() {

    private data class Local(
        val selectedAnchor: HcmLandmark = ListingCatalog.defaultAnchor,
        val radiusKm: Double = 5.0,
        val showRadiusCircle: Boolean = true,
        val showHeatmap: Boolean = false,
        val searchAroundLat: Double? = null,
        val searchAroundLng: Double? = null,
        val zoomLevel: Float = 13.5f,
        val selectedListingId: String? = null,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reloadTrigger = MutableStateFlow(0)

    private fun observeDirectory() = combine(
        listingRepository.observeActiveListings(),
        userDirectoryRepository.observeUsers(),
        userDirectoryRepository.observeLifestyleProfiles()
    ) { listings, users, profiles -> Triple(listings, users, profiles) }

    val uiState: StateFlow<MapViewUiState> =
        combine(session.userIdFlow(), reloadTrigger) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(MapViewUiState(isLoading = false))
                } else {
                    combine(
                        observeDirectory(),
                        savedListingRepository.observeSavedListings(uid),
                        sessionBridge.activeFilter,
                        local
                    ) { bundle, savedDocs, activeFilter, l ->
                        val centerLat = l.searchAroundLat ?: l.selectedAnchor.latitude
                        val centerLng = l.searchAroundLng ?: l.selectedAnchor.longitude
                        val enriched = ListingMetaEnricher.enrichList(
                            listings = bundle.first,
                            currentUserId = uid,
                            usersById = bundle.second,
                            profilesById = bundle.third,
                            savedListings = savedDocs,
                            anchorLat = centerLat,
                            anchorLng = centerLng
                        )
                        val criteria = if (l.searchAroundLat != null && l.searchAroundLng != null) {
                            activeFilter.copy(
                                centerLat = l.searchAroundLat,
                                centerLng = l.searchAroundLng,
                                radiusKm = l.radiusKm
                            )
                        } else if (l.showRadiusCircle) {
                            activeFilter.copy(
                                centerLat = centerLat,
                                centerLng = centerLng,
                                radiusKm = l.radiusKm
                            )
                        } else {
                            activeFilter.copy(radiusKm = null)
                        }
                        val visibleListings = ListingRanker.filterAndRank(enriched, criteria)
                        val clusters = GeoUtils.clusterListings(visibleListings, l.zoomLevel)
                        val heatmap = GeoUtils.districtPriceHeatmap(bundle.first)
                        val selectedItem = visibleListings.firstOrNull { it.listing.id == l.selectedListingId }
                            ?: enriched.firstOrNull { it.listing.id == l.selectedListingId }

                        MapViewUiState(
                            isLoading = false,
                            listings = visibleListings,
                            clusters = clusters,
                            heatmapCells = heatmap,
                            selectedAnchor = l.selectedAnchor,
                            radiusKm = l.radiusKm,
                            showRadiusCircle = l.showRadiusCircle,
                            showHeatmap = l.showHeatmap,
                            searchAroundCenterLat = l.searchAroundLat,
                            searchAroundCenterLng = l.searchAroundLng,
                            zoomLevel = l.zoomLevel,
                            selectedListing = selectedItem,
                            userMessage = l.userMessage
                        )
                    }.catch { err ->
                        emit(
                            MapViewUiState(
                                isLoading = false,
                                errorMessage = err.message ?: "Không tải được dữ liệu bản đồ"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapViewUiState())

    fun selectAnchor(landmark: HcmLandmark) {
        local.update {
            it.copy(
                selectedAnchor = landmark,
                searchAroundLat = null,
                searchAroundLng = null,
                selectedListingId = null
            )
        }
    }

    fun selectRadiusKm(km: Double) {
        local.update { it.copy(radiusKm = km, showRadiusCircle = true) }
    }

    fun toggleRadiusCircle() {
        local.update { it.copy(showRadiusCircle = !it.showRadiusCircle) }
    }

    fun toggleHeatmap() {
        local.update { it.copy(showHeatmap = !it.showHeatmap) }
    }

    fun updateZoom(zoom: Float) {
        local.update { it.copy(zoomLevel = zoom) }
    }

    fun searchAroundPoint(lat: Double, lng: Double) {
        local.update {
            it.copy(
                searchAroundLat = lat,
                searchAroundLng = lng,
                showRadiusCircle = true,
                userMessage = "Đã tìm tin trong bán kính ${it.radiusKm.toInt()} km quanh tâm bản đồ"
            )
        }
    }

    fun selectListing(item: ListingWithMeta?) {
        local.update { it.copy(selectedListingId = item?.listing?.id) }
    }

    fun toggleSave(listingId: String) {
        val uid = session.currentUserIdOrNull()
        if (uid == null) {
            local.update { it.copy(userMessage = NOT_SIGNED_IN_MESSAGE) }
            return
        }
        viewModelScope.launch {
            when (val res = savedListingRepository.toggleSave(uid, listingId)) {
                is AppResult.Success -> {
                    local.update {
                        it.copy(userMessage = if (res.data) "Đã lưu tin" else "Đã bỏ lưu tin")
                    }
                }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reloadTrigger.update { it + 1 }
}
