package com.homie.app.feature.listings.ui

import com.homie.app.feature.listings.domain.DistrictHeatmapCell
import com.homie.app.feature.listings.domain.ListingCluster
import com.homie.app.feature.listings.model.HcmLandmark
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta

data class MapViewUiState(
    val isLoading: Boolean = true,
    val listings: List<ListingWithMeta> = emptyList(),
    val clusters: List<ListingCluster> = emptyList(),
    val heatmapCells: List<DistrictHeatmapCell> = emptyList(),
    val selectedAnchor: HcmLandmark = ListingCatalog.defaultAnchor,
    val radiusKm: Double = 5.0,
    val showRadiusCircle: Boolean = true,
    val showHeatmap: Boolean = false,
    val searchAroundCenterLat: Double? = null,
    val searchAroundCenterLng: Double? = null,
    val zoomLevel: Float = 13.5f,
    val selectedListing: ListingWithMeta? = null,
    val errorMessage: String? = null,
    val userMessage: String? = null
)
