package com.homie.app.feature.listings.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.domain.DistrictPriceTier
import com.homie.app.feature.listings.domain.GeoUtils
import com.homie.app.feature.listings.domain.ListingCluster
import com.homie.app.feature.listings.model.HcmLandmark
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.common.CompatibilityPill
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.listings.ui.common.ListingsScaffold
import com.homie.app.navigation.HomieRoutes
import kotlin.math.roundToInt

@Composable
fun MapViewScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val viewModel: MapViewViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val hasMapsApiKey = remember(context) { isMapsApiKeyConfigured(context) }

    MapViewContent(
        state = state,
        hasMapsApiKey = hasMapsApiKey,
        onBack = onBack,
        onSelectAnchor = viewModel::selectAnchor,
        onSelectRadiusKm = viewModel::selectRadiusKm,
        onToggleRadiusCircle = viewModel::toggleRadiusCircle,
        onToggleHeatmap = viewModel::toggleHeatmap,
        onZoomChange = viewModel::updateZoom,
        onSearchAround = viewModel::searchAroundPoint,
        onSelectListing = viewModel::selectListing,
        onToggleSave = viewModel::toggleSave,
        onOpenDetail = { id -> onNavigate(HomieRoutes.listingDetail(id)) },
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapViewContent(
    state: MapViewUiState,
    hasMapsApiKey: Boolean,
    onBack: () -> Unit,
    onSelectAnchor: (HcmLandmark) -> Unit,
    onSelectRadiusKm: (Double) -> Unit,
    onToggleRadiusCircle: () -> Unit,
    onToggleHeatmap: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onSearchAround: (Double, Double) -> Unit,
    onSelectListing: (ListingWithMeta?) -> Unit,
    onToggleSave: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit
) {
    ListingsScaffold(
        title = "Bản đồ tin đăng",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            IconButton(onClick = onToggleRadiusCircle) {
                Icon(
                    imageVector = Icons.Default.Radar,
                    contentDescription = "Bật/tắt vòng bán kính",
                    tint = if (state.showRadiusCircle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onToggleHeatmap) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = "Heatmap giá thuê",
                    tint = if (state.showHeatmap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.errorMessage != null -> ErrorState(state.errorMessage, onRetry, Modifier.padding(padding))
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    // Anchor & radius quick bar
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf(2.0, 5.0, 10.0), key = { it }) { km ->
                            FilterChip(
                                selected = state.showRadiusCircle && state.radiusKm == km,
                                onClick = { onSelectRadiusKm(km) },
                                label = { Text("${km.toInt()} km") }
                            )
                        }
                        items(ListingCatalog.landmarks, key = { it.id }) { lm ->
                            FilterChip(
                                selected = state.selectedAnchor.id == lm.id,
                                onClick = { onSelectAnchor(lm) },
                                label = { Text(lm.name) }
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val centerLat = state.searchAroundCenterLat ?: state.selectedAnchor.latitude
                        val centerLng = state.searchAroundCenterLng ?: state.selectedAnchor.longitude

                        if (hasMapsApiKey) {
                            RealGoogleMapLayer(
                                state = state,
                                centerLat = centerLat,
                                centerLng = centerLng,
                                onZoomChange = onZoomChange,
                                onSelectListing = onSelectListing,
                                onSearchAround = onSearchAround
                            )
                        } else {
                            InteractiveFallbackMapLayer(
                                state = state,
                                centerLat = centerLat,
                                centerLng = centerLng,
                                onZoomChange = onZoomChange,
                                onSelectListing = onSelectListing,
                                onSearchAround = onSearchAround
                            )
                        }

                        if (state.showHeatmap) {
                            HeatmapLegend(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    state.selectedListing?.let { selected ->
        ModalBottomSheet(onDismissRequest = { onSelectListing(null) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ListingFormatters.formatVndPerMonth(selected.listing.pricePerMonthVnd),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (selected.compatibility != null) {
                        CompatibilityPill(percent = selected.compatibilityPercent)
                    }
                }
                Text(
                    text = selected.listing.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                val distText = ListingFormatters.formatDistanceAndTime(selected.distanceKm, selected.estimatedMinutes)
                Text(
                    text = listOfNotNull(
                        "${selected.listing.address}, ${selected.listing.district}",
                        distText
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = { onToggleSave(selected.listing.id) }) {
                        Icon(
                            imageVector = if (selected.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = null
                        )
                        Text(if (selected.isSaved) " Đã lưu" else " Lưu tin")
                    }
                    Button(
                        onClick = {
                            val id = selected.listing.id
                            onSelectListing(null)
                            onOpenDetail(id)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Xem chi tiết tin")
                    }
                }
            }
        }
    }
}

@Composable
private fun RealGoogleMapLayer(
    state: MapViewUiState,
    centerLat: Double,
    centerLng: Double,
    onZoomChange: (Float) -> Unit,
    onSelectListing: (ListingWithMeta?) -> Unit,
    onSearchAround: (Double, Double) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(centerLat, centerLng), state.zoomLevel)
    }

    LaunchedEffect(centerLat, centerLng) {
        cameraPositionState.animate(
            CameraUpdateFactory.newLatLngZoom(LatLng(centerLat, centerLng), state.zoomLevel)
        )
    }

    LaunchedEffect(cameraPositionState.position.zoom) {
        onZoomChange(cameraPositionState.position.zoom)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false)
        ) {
            if (state.showRadiusCircle) {
                Circle(
                    center = LatLng(centerLat, centerLng),
                    radius = state.radiusKm * 1000.0,
                    strokeColor = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3f,
                    fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                )
            }

            if (state.showHeatmap) {
                state.heatmapCells.forEach { cell ->
                    val color = heatmapColor(cell.tier)
                    Circle(
                        center = LatLng(cell.centerLat, cell.centerLng),
                        radius = 1800.0,
                        strokeColor = color,
                        strokeWidth = 2f,
                        fillColor = color.copy(alpha = 0.28f)
                    )
                }
            }

            state.clusters.forEach { cluster ->
                key(cluster.id) {
                    val markerState = rememberUpdatedMarkerState(
                        position = LatLng(cluster.latitude, cluster.longitude)
                    )
                    MarkerComposable(
                        keys = arrayOf<Any>(cluster.id, cluster.count, state.selectedListing?.listing?.id ?: ""),
                        state = markerState,
                        onClick = {
                            if (cluster.isSingle) {
                                onSelectListing(cluster.singleItem)
                            } else {
                                val nextZoom = (cameraPositionState.position.zoom + 1.8f).coerceAtMost(16f)
                                onZoomChange(nextZoom)
                                coroutineScope.launch {
                                    cameraPositionState.animate(
                                        CameraUpdateFactory.newLatLngZoom(
                                            LatLng(cluster.latitude, cluster.longitude),
                                            nextZoom
                                        )
                                    )
                                }
                            }
                            true
                        }
                    ) {
                        MapPriceMarkerChip(
                            cluster = cluster,
                            isSelected = cluster.singleItem?.listing?.id == state.selectedListing?.listing?.id
                        )
                    }
                }
            }
        }

        Button(
            onClick = {
                val target = cameraPositionState.position.target
                onSearchAround(target.latitude, target.longitude)
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = null)
            Text(" Tìm quanh đây (${state.listings.size})")
        }
    }
}

@Composable
private fun InteractiveFallbackMapLayer(
    state: MapViewUiState,
    centerLat: Double,
    centerLng: Double,
    onZoomChange: (Float) -> Unit,
    onSelectListing: (ListingWithMeta?) -> Unit,
    onSearchAround: (Double, Double) -> Unit
) {
    // HCMC bounding box for deterministic interactive preview when MAPS_API_KEY is not configured
    val latSpan = if (state.zoomLevel < 12.5f) 0.16 else 0.08
    val lngSpan = if (state.zoomLevel < 12.5f) 0.18 else 0.09
    val minLat = centerLat - latSpan / 2.0
    val minLng = centerLng - lngSpan / 2.0
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val radiusColor = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        fun project(lat: Double, lng: Double): Offset {
            val xNorm = ((lng - minLng) / lngSpan).toFloat()
            val yNorm = 1f - ((lat - minLat) / latSpan).toFloat()
            return Offset(xNorm * widthPx, yNorm * heightPx)
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle street grid
            for (i in 1..6) {
                val x = widthPx * i / 7f
                val y = heightPx * i / 7f
                drawLine(gridColor, Offset(x, 0f), Offset(x, heightPx), strokeWidth = 1.5f)
                drawLine(gridColor, Offset(0f, y), Offset(widthPx, y), strokeWidth = 1.5f)
            }

            // Heatmap district overlays
            if (state.showHeatmap) {
                state.heatmapCells.forEach { cell ->
                    val pos = project(cell.centerLat, cell.centerLng)
                    val color = heatmapColor(cell.tier)
                    drawCircle(
                        color = color.copy(alpha = 0.28f),
                        radius = 72f,
                        center = pos
                    )
                    drawCircle(
                        color = color,
                        radius = 72f,
                        center = pos,
                        style = Stroke(width = 2f)
                    )
                }
            }

            // Search radius circle around anchor
            if (state.showRadiusCircle) {
                val anchorCenter = project(centerLat, centerLng)
                val kmInLatDegrees = state.radiusKm / 111.0
                val radiusPx = ((kmInLatDegrees / latSpan) * heightPx).toFloat()
                drawCircle(
                    color = radiusColor.copy(alpha = 0.12f),
                    radius = radiusPx,
                    center = anchorCenter
                )
                drawCircle(
                    color = radiusColor,
                    radius = radiusPx,
                    center = anchorCenter,
                    style = Stroke(width = 3f)
                )
                drawCircle(
                    color = radiusColor,
                    radius = 10f,
                    center = anchorCenter
                )
            }
        }

        // Price & cluster markers
        state.clusters.forEach { cluster ->
            val pt = project(cluster.latitude, cluster.longitude)
            if (pt.x in -40f..(widthPx + 40f) && pt.y in -40f..(heightPx + 40f)) {
                Box(
                    modifier = Modifier.offset {
                        IntOffset((pt.x - 44).roundToInt(), (pt.y - 22).roundToInt())
                    }
                ) {
                    MapPriceMarkerChip(
                        cluster = cluster,
                        isSelected = cluster.singleItem?.listing?.id == state.selectedListing?.listing?.id,
                        modifier = Modifier.clickable {
                            if (cluster.isSingle) {
                                onSelectListing(cluster.singleItem)
                            } else {
                                onZoomChange((state.zoomLevel + 1.5f).coerceAtMost(15f))
                            }
                        }
                    )
                }
            }
        }

        // Zoom controls + fallback notice
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(shape = CircleShape, tonalElevation = 3.dp) {
                IconButton(onClick = { onZoomChange((state.zoomLevel + 1f).coerceAtMost(16f)) }) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Phóng to")
                }
            }
            Surface(shape = CircleShape, tonalElevation = 3.dp) {
                IconButton(onClick = { onZoomChange((state.zoomLevel - 1f).coerceAtLeast(10f)) }) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Thu nhỏ")
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            ) {
                Text(
                    text = "Bản đồ khu vực TP.HCM • Chạm mốc giá để xem chi tiết",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = { onSearchAround(centerLat, centerLng) }) {
                Icon(Icons.Default.MyLocation, contentDescription = null)
                Text(" Tìm quanh đây (${state.listings.size} tin)")
            }
        }
    }
}

@Composable
private fun MapPriceMarkerChip(
    cluster: ListingCluster,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val single = cluster.singleItem
    val label = if (cluster.isSingle && single != null) {
        ListingFormatters.formatMarkerPrice(single.listing.pricePerMonthVnd)
    } else {
        "${cluster.count} tin"
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = when {
            isSelected -> MaterialTheme.colorScheme.primary
            !cluster.isSingle -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.surface
        },
        shadowElevation = 4.dp
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = when {
                isSelected -> MaterialTheme.colorScheme.onPrimary
                !cluster.isSingle -> MaterialTheme.colorScheme.onSecondary
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun HeatmapLegend(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Heatmap giá thuê", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            LegendDot(Color(0xFF2E7D32), "< 3 tr / tháng")
            LegendDot(Color(0xFFEF6C00), "3 - 4.8 tr")
            LegendDot(Color(0xFFC62828), "> 4.8 tr / tháng")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

private fun heatmapColor(tier: DistrictPriceTier): Color = when (tier) {
    DistrictPriceTier.LOW -> Color(0xFF2E7D32)
    DistrictPriceTier.MEDIUM -> Color(0xFFEF6C00)
    DistrictPriceTier.HIGH -> Color(0xFFC62828)
}

private fun isMapsApiKeyConfigured(context: Context): Boolean = runCatching {
    @Suppress("DEPRECATION")
    val appInfo = context.packageManager.getApplicationInfo(
        context.packageName,
        PackageManager.GET_META_DATA
    )
    val key = appInfo.metaData?.getString("com.google.android.geo.API_KEY").orEmpty().trim()
    key.isNotEmpty() && !key.startsWith("\${")
}.getOrDefault(false)

@Preview(name = "MapView Light", showBackground = true)
@Preview(
    name = "MapView Dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun MapViewPreview() {
    val metas = FakeListingsSeed.listings.take(6).map { ListingWithMeta(it) }
    HomieTheme {
        Surface {
            MapViewContent(
                state = MapViewUiState(
                    isLoading = false,
                    listings = metas,
                    clusters = GeoUtils.clusterListings(metas, 13.5f),
                    heatmapCells = GeoUtils.districtPriceHeatmap(FakeListingsSeed.listings),
                    showHeatmap = true
                ),
                hasMapsApiKey = false,
                onBack = {},
                onSelectAnchor = {},
                onSelectRadiusKm = {},
                onToggleRadiusCircle = {},
                onToggleHeatmap = {},
                onZoomChange = {},
                onSearchAround = { _, _ -> },
                onSelectListing = {},
                onToggleSave = {},
                onOpenDetail = {},
                onRetry = {},
                onMessageShown = {}
            )
        }
    }
}
