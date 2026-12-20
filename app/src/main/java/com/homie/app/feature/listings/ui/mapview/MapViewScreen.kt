package com.homie.app.feature.listings.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.ListingType
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieMatchBadge
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.domain.DistrictPriceTier
import com.homie.app.feature.listings.domain.GeoUtils
import com.homie.app.feature.listings.model.HcmLandmark
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.navigation.HomieRoutes
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.io.File
import kotlin.math.abs

private val OsmStandardTileSource = XYTileSource(
    "OsmStandard",
    3,
    19,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/"),
    "© OpenStreetMap contributors"
)

/**
 * Inverts light OSM tiles into a cool Deep Abyss dark map while keeping ocean/river blues natural.
 */
private fun createDarkMapColorFilter(): ColorMatrixColorFilter {
    val invert = ColorMatrix(
        floatArrayOf(
            -0.88f, 0f, 0f, 0f, 235f,
            0f, -0.88f, 0f, 0f, 240f,
            0f, 0f, -0.82f, 0f, 246f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    return ColorMatrixColorFilter(invert)
}

@Composable
fun MapViewScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val viewModel: MapViewViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    MapViewContent(
        state = state,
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

@Composable
internal fun MapViewContent(
    state: MapViewUiState,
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
    HomieScaffold(
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.isLoading -> LoadingState()
                state.errorMessage != null -> ErrorState(state.errorMessage, onRetry)
                else -> {
                    val centerLat = state.searchAroundCenterLat ?: state.selectedAnchor.latitude
                    val centerLng = state.searchAroundCenterLng ?: state.selectedAnchor.longitude

                    if (LocalInspectionMode.current) {
                        PreviewMapPlaceholder(
                            listingsCount = state.listings.size,
                            onSearchAround = { onSearchAround(centerLat, centerLng) }
                        )
                    } else {
                        OsmMapLayer(
                            state = state,
                            centerLat = centerLat,
                            centerLng = centerLng,
                            onZoomChange = onZoomChange,
                            onSelectListing = onSelectListing,
                            onSearchAround = onSearchAround,
                            onRecenterAnchor = { onSelectAnchor(state.selectedAnchor) }
                        )
                    }
                }
            }

            // Soft top atmospheric scrim so floating glass controls stay ultra-crisp over bright OSM streets
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to MaterialTheme.colorScheme.background.copy(alpha = 0.80f),
                            0.62f to MaterialTheme.colorScheme.background.copy(alpha = 0.32f),
                            1.0f to Color.Transparent
                        )
                    )
            )

            // Floating glass top bar + filter pills overlaid on the full-bleed map
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        HomieIconGlassButton(
                            onClick = onBack,
                            contentDescription = "Quay lại",
                            size = 42.dp
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null
                            )
                        }
                        HomieGlassPill(elevated = true) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.listings.isNotEmpty()) {
                                                HomieTheme.tokens.success
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                )
                                Text(
                                    text = "Bản đồ · ${state.listings.size} phòng",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomieIconGlassButton(
                            onClick = onToggleRadiusCircle,
                            contentDescription = "Bật/tắt vòng bán kính",
                            size = 42.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Radar,
                                contentDescription = null,
                                tint = if (state.showRadiusCircle) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        HomieIconGlassButton(
                            onClick = onToggleHeatmap,
                            contentDescription = "Heatmap giá thuê",
                            size = 42.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = if (state.showHeatmap) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                if (!state.isLoading && state.errorMessage == null) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(listOf(2.0, 5.0, 10.0), key = { it }) { km ->
                            HomieFilterChip(
                                label = "${km.toInt()} km",
                                selected = state.showRadiusCircle && state.radiusKm == km,
                                onClick = { onSelectRadiusKm(km) }
                            )
                        }
                        item(key = "filter_sep") {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                            )
                        }
                        items(ListingCatalog.landmarks, key = { it.id }) { lm ->
                            val isSelected = state.selectedAnchor.id == lm.id && state.searchAroundCenterLat == null
                            HomieFilterChip(
                                label = lm.name,
                                selected = isSelected,
                                onClick = { onSelectAnchor(lm) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = if (isSelected) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }

                    // Compact pin/heatmap legends row
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (state.showHeatmap) {
                            HeatmapLegend()
                        } else {
                            PinColorLegend()
                        }
                    }
                }
            }

            // Frosted HomieGlassCard preview sheet at the bottom when a listing pin is selected
            state.selectedListing?.let { selected ->
                SelectedListingPreviewCard(
                    selected = selected,
                    onClose = { onSelectListing(null) },
                    onToggleSave = { onToggleSave(selected.listing.id) },
                    onOpenDetail = {
                        val id = selected.listing.id
                        onSelectListing(null)
                        onOpenDetail(id)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun OsmMapLayer(
    state: MapViewUiState,
    centerLat: Double,
    centerLng: Double,
    onZoomChange: (Float) -> Unit,
    onSelectListing: (ListingWithMeta?) -> Unit,
    onSearchAround: (Double, Double) -> Unit,
    onRecenterAnchor: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tokens = HomieTheme.tokens
    val isDark = tokens.isDark
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val successColor = tokens.success
    val surfaceElevated = tokens.glassSurfaceElevated
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val outlineColor = MaterialTheme.colorScheme.outline

    val latestOnZoomChange by rememberUpdatedState(onZoomChange)
    val latestOnSelectListing by rememberUpdatedState(onSelectListing)

    val drawableCache = remember { mutableMapOf<String, Drawable>() }

    // Configure osmdroid tile cache & user agent before constructing MapView, and create MapView once.
    val mapView = remember(context) {
        configureOsmdroid(context)
        MapView(context).apply {
            // Prevent osmdroid from permanently destroying tile writer & repository on transient Compose detaches
            setDestroyMode(false)
            setTileSource(OsmStandardTileSource)
            setUseDataConnection(true)
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            minZoomLevel = 10.0
            maxZoomLevel = 18.5
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            overlayManager.tilesOverlay.setColorFilter(if (isDark) createDarkMapColorFilter() else null)
            controller.setZoom(state.zoomLevel.toDouble())
            controller.setCenter(GeoPoint(centerLat, centerLng))
            onResume()
        }
    }

    // Bind MapView resume/pause to lifecycle without calling onDetach() prematurely.
    DisposableEffect(lifecycleOwner, mapView) {
        mapView.onResume()
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean = false

            override fun onZoom(event: ZoomEvent?): Boolean {
                val z = (event?.zoomLevel ?: mapView.zoomLevelDouble).toFloat()
                if (abs(z - state.zoomLevel) >= 0.45f) {
                    latestOnZoomChange(z)
                }
                return false
            }
        }
        mapView.addMapListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.removeMapListener(listener)
            mapView.onPause()
        }
    }

    // Animate camera smoothly when the selected anchor or search-around center changes
    LaunchedEffect(centerLat, centerLng) {
        val currentCenter = mapView.mapCenter
        val moved = abs(currentCenter.latitude - centerLat) > 0.0005 ||
            abs(currentCenter.longitude - centerLng) > 0.0005
        if (moved) {
            mapView.controller.animateTo(GeoPoint(centerLat, centerLng))
        }
    }

    // Switch OSM Light <-> Deep Abyss Dark filter reactively with app theme
    LaunchedEffect(isDark) {
        mapView.overlayManager.tilesOverlay.setColorFilter(
            if (isDark) createDarkMapColorFilter() else null
        )
        mapView.invalidate()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { mapView },
            update = { map ->
                rebuildOsmOverlays(
                    context = context,
                    map = map,
                    state = state,
                    centerLat = centerLat,
                    centerLng = centerLng,
                    isDark = isDark,
                    primaryArgb = primaryColor.toArgb(),
                    secondaryArgb = secondaryColor.toArgb(),
                    tertiaryArgb = tertiaryColor.toArgb(),
                    successArgb = successColor.toArgb(),
                    surfaceArgb = surfaceElevated.toArgb(),
                    onSurfaceArgb = onSurfaceColor.toArgb(),
                    borderArgb = outlineColor.toArgb(),
                    drawableCache = drawableCache,
                    onSelectListing = { selected ->
                        latestOnSelectListing(selected)
                        if (selected != null) {
                            map.controller.animateTo(
                                GeoPoint(selected.listing.latitude, selected.listing.longitude)
                            )
                        }
                    },
                    onZoomIntoCluster = { lat, lng ->
                        val nextZoom = (map.zoomLevelDouble + 1.8).coerceAtMost(17.5)
                        map.controller.animateTo(GeoPoint(lat, lng), nextZoom, 350L)
                        latestOnZoomChange(nextZoom.toFloat())
                    }
                )
            },
            onRelease = { it.onDetach() }
        )

        // Right-edge floating glass control dock: Zoom In, Zoom Out, Recenter to Anchor
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomieIconGlassButton(
                onClick = {
                    mapView.controller.zoomIn()
                    onZoomChange((mapView.zoomLevelDouble + 1.0).coerceAtMost(18.0).toFloat())
                },
                contentDescription = "Phóng to",
                size = 44.dp
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = null)
            }
            HomieIconGlassButton(
                onClick = {
                    mapView.controller.zoomOut()
                    onZoomChange((mapView.zoomLevelDouble - 1.0).coerceAtLeast(10.0).toFloat())
                },
                contentDescription = "Thu nhỏ",
                size = 44.dp
            ) {
                Icon(Icons.Rounded.ZoomOut, contentDescription = null)
            }
            HomieIconGlassButton(
                onClick = {
                    onRecenterAnchor()
                    mapView.controller.animateTo(
                        GeoPoint(state.selectedAnchor.latitude, state.selectedAnchor.longitude),
                        13.5,
                        400L
                    )
                },
                contentDescription = "Về khu vực mốc",
                size = 44.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.GpsFixed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Bottom controls when no listing preview card is open (zero overlap with © OSM)
        if (state.selectedListing == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.listings.isEmpty()) {
                    HomieGlassPill(
                        elevated = true,
                        onClick = {
                            onRecenterAnchor()
                            mapView.controller.animateTo(
                                GeoPoint(state.selectedAnchor.latitude, state.selectedAnchor.longitude),
                                13.5,
                                400L
                            )
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Chưa có phòng ở đây · Quay về ${state.selectedAnchor.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    HomieGlassPill(
                        modifier = Modifier.align(Alignment.CenterStart)
                    ) {
                        Text(
                            text = "© OSM",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HomieGradientButton(
                        text = "Tìm quanh đây (${state.listings.size})",
                        onClick = {
                            val center = mapView.mapCenter
                            onSearchAround(
                                center?.latitude ?: centerLat,
                                center?.longitude ?: centerLng
                            )
                        },
                        shape = CircleShape,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
    }
}

private fun configureOsmdroid(context: Context) {
    val cfg = Configuration.getInstance()
    cfg.load(context, context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE))
    cfg.userAgentValue = "HomieAndroidApp/1.0 (${context.packageName})"
    val baseDir = File(context.cacheDir, "osmdroid").apply { mkdirs() }
    val tileDir = File(baseDir, "tiles").apply { mkdirs() }
    cfg.osmdroidBasePath = baseDir
    cfg.osmdroidTileCache = tileDir
}

private fun rebuildOsmOverlays(
    context: Context,
    map: MapView,
    state: MapViewUiState,
    centerLat: Double,
    centerLng: Double,
    isDark: Boolean,
    primaryArgb: Int,
    secondaryArgb: Int,
    tertiaryArgb: Int,
    successArgb: Int,
    surfaceArgb: Int,
    onSurfaceArgb: Int,
    borderArgb: Int,
    drawableCache: MutableMap<String, Drawable>,
    onSelectListing: (ListingWithMeta?) -> Unit,
    onZoomIntoCluster: (Double, Double) -> Unit
) {
    map.overlays.clear()

    // 0. Tap on empty map background dismisses the selected listing preview sheet
    val tapDismissOverlay = MapEventsOverlay(object : MapEventsReceiver {
        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
            if (state.selectedListing != null) {
                onSelectListing(null)
                return true
            }
            return false
        }

        override fun longPressHelper(p: GeoPoint?): Boolean = false
    })
    map.overlays.add(tapDismissOverlay)

    // 1. District rent price heatmap zones + crisp district price labels
    if (state.showHeatmap) {
        state.heatmapCells.forEach { cell ->
            val color = heatmapColor(cell.tier)
            val center = GeoPoint(cell.centerLat, cell.centerLng)
            val poly = Polygon().apply {
                points = Polygon.pointsAsCircle(center, 1800.0)
                fillPaint.color = color.copy(alpha = 0.20f).toArgb()
                outlinePaint.color = color.copy(alpha = 0.72f).toArgb()
                outlinePaint.strokeWidth = 2.5f
                setOnClickListener { _, _, _ -> false }
            }
            map.overlays.add(poly)

            val avgLabel = "${cell.district} · ${ListingFormatters.formatMarkerPrice(cell.averagePriceVnd)}"
            val heatKey = "heat_${avgLabel}_${color.toArgb()}"
            val heatIcon = drawableCache.getOrPut(heatKey) {
                createCompactTagDrawable(
                    context = context,
                    label = avgLabel,
                    bgArgb = color.copy(alpha = 0.92f).toArgb(),
                    fgArgb = android.graphics.Color.WHITE
                )
            }
            val labelMarker = Marker(map).apply {
                position = center
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = heatIcon
                infoWindow = null
                setOnMarkerClickListener { _, _ -> false }
            }
            map.overlays.add(labelMarker)
        }
    }

    // 2. Refined dashed search radius circle + labeled landmark anchor pin
    if (state.showRadiusCircle) {
        val anchorGeo = GeoPoint(centerLat, centerLng)
        val density = context.resources.displayMetrics.density
        val radiusPoly = Polygon().apply {
            points = Polygon.pointsAsCircle(anchorGeo, state.radiusKm * 1000.0)
            fillPaint.color = Color(primaryArgb).copy(alpha = 0.08f).toArgb()
            outlinePaint.color = Color(primaryArgb).copy(alpha = 0.85f).toArgb()
            outlinePaint.strokeWidth = 2.2f * density
            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(9f * density, 6f * density), 0f)
            setOnClickListener { _, _, _ -> false }
        }
        map.overlays.add(radiusPoly)

        val anchorLabel = if (state.searchAroundCenterLat != null) "Tâm tìm kiếm" else state.selectedAnchor.name
        val anchorKey = "anchor_${anchorLabel}_${primaryArgb}_${isDark}"
        val anchorDrawable = drawableCache.getOrPut(anchorKey) {
            createAnchorLandmarkDrawable(
                context = context,
                label = anchorLabel,
                accentArgb = primaryArgb,
                pillBgArgb = surfaceArgb,
                pillTextArgb = onSurfaceArgb
            )
        }
        val anchorMarker = Marker(map).apply {
            position = anchorGeo
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_TOP)
            icon = anchorDrawable
            infoWindow = null
            setOnMarkerClickListener { _, _ -> true }
        }
        map.overlays.add(anchorMarker)
    }

    // 3. Airbnb-grade room speech-bubble pins & glowing cluster badges (draw selected pin LAST on top!)
    val selectedId = state.selectedListing?.listing?.id
    val orderedClusters = state.clusters.sortedBy {
        if (it.isSingle && it.singleItem?.listing?.id == selectedId) 1 else 0
    }

    orderedClusters.forEach { cluster ->
        val single = cluster.singleItem
        val isSingleCluster = cluster.isSingle && single != null
        val isSelected = isSingleCluster && single?.listing?.id == selectedId
        val markerIcon = if (isSingleCluster && single != null) {
            val item = single
            val priceText = ListingFormatters.formatMarkerPrice(item.listing.pricePerMonthVnd)
            val matchPct = item.compatibilityPercent
            val fullLabel = if (isSelected && item.compatibility != null) {
                "$priceText · $matchPct%"
            } else {
                priceText
            }
            val dotArgb = when {
                item.compatibility != null && matchPct >= 85 -> successArgb
                item.listing.type == ListingType.SEEKING_ROOM -> tertiaryArgb
                else -> primaryArgb
            }
            val pinKey = "pin_${fullLabel}_${dotArgb}_${isSelected}_${isDark}"
            drawableCache.getOrPut(pinKey) {
                createRoomSpeechPinDrawable(
                    context = context,
                    label = fullLabel,
                    dotArgb = dotArgb,
                    isSelected = isSelected,
                    accentStartArgb = primaryArgb,
                    accentEndArgb = secondaryArgb,
                    surfaceArgb = surfaceArgb,
                    textArgb = onSurfaceArgb,
                    borderArgb = borderArgb
                )
            }
        } else {
            val clusterLabel = "${cluster.count} phòng"
            val clusterKey = "cluster_${clusterLabel}_${primaryArgb}_${secondaryArgb}"
            drawableCache.getOrPut(clusterKey) {
                createClusterBubbleDrawable(
                    context = context,
                    count = cluster.count,
                    accentStartArgb = primaryArgb,
                    accentEndArgb = secondaryArgb
                )
            }
        }

        val marker = Marker(map).apply {
            position = GeoPoint(cluster.latitude, cluster.longitude)
            setAnchor(
                Marker.ANCHOR_CENTER,
                if (isSingleCluster) Marker.ANCHOR_BOTTOM else Marker.ANCHOR_CENTER
            )
            icon = markerIcon
            infoWindow = null
            setOnMarkerClickListener { _, _ ->
                if (isSingleCluster && single != null) {
                    onSelectListing(single)
                } else {
                    onZoomIntoCluster(cluster.latitude, cluster.longitude)
                }
                true
            }
        }
        map.overlays.add(marker)
    }

    map.invalidate()
}

/**
 * Speech-bubble room price pin with downward pointer triangle, real shadow, status dot,
 * and Ocean gradient elevation when selected.
 */
private fun createRoomSpeechPinDrawable(
    context: Context,
    label: String,
    dotArgb: Int,
    isSelected: Boolean,
    accentStartArgb: Int,
    accentEndArgb: Int,
    surfaceArgb: Int,
    textArgb: Int,
    borderArgb: Int
): Drawable {
    val d = context.resources.displayMetrics.density
    val scale = if (isSelected) 1.08f else 1.0f

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isSelected) android.graphics.Color.WHITE else textArgb
        textSize = 12.5f * d * scale
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val textW = textPaint.measureText(label)
    val fm = textPaint.fontMetrics
    val textH = fm.descent - fm.ascent

    val dotRadius = 3.8f * d * scale
    val dotGap = 6f * d * scale
    val padH = 10.5f * d * scale
    val padV = 6.5f * d * scale
    val tailH = 6.5f * d * scale
    val tailHalfW = 5.5f * d * scale
    val shadowPad = 6f * d

    val contentW = (dotRadius * 2f) + dotGap + textW
    val pillW = contentW + padH * 2f
    val pillH = textH + padV * 2f
    val bmpW = (pillW + shadowPad * 2f).toInt().coerceAtLeast(1)
    val bmpH = (pillH + tailH + shadowPad * 2f).toInt().coerceAtLeast(1)

    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    val left = shadowPad
    val top = shadowPad * 0.7f
    val right = left + pillW
    val bottom = top + pillH
    val radius = pillH / 2f
    val cx = left + pillW / 2f

    // Build unified speech bubble + pointer path
    val bubblePath = Path().apply {
        addRoundRect(RectF(left, top, right, bottom), radius, radius, Path.Direction.CW)
        moveTo(cx - tailHalfW, bottom - 1.5f * d)
        lineTo(cx, bottom + tailH)
        lineTo(cx + tailHalfW, bottom - 1.5f * d)
        close()
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        if (isSelected) {
            shader = LinearGradient(left, top, right, bottom, accentStartArgb, accentEndArgb, Shader.TileMode.CLAMP)
            setShadowLayer(4.5f * d, 0f, 2.5f * d, android.graphics.Color.argb(115, 2, 132, 199))
        } else {
            color = surfaceArgb
            setShadowLayer(4f * d, 0f, 2f * d, android.graphics.Color.argb(72, 10, 25, 40))
        }
    }
    canvas.drawPath(bubblePath, fillPaint)

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (isSelected) 1.8f * d else 1.2f * d
        color = if (isSelected) android.graphics.Color.WHITE else borderArgb
    }
    canvas.drawPath(bubblePath, strokePaint)

    // Status indicator dot (High match = emerald, Has room = ocean blue, Seeking = amber)
    val dotCx = left + padH + dotRadius
    val dotCy = top + pillH / 2f
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isSelected) android.graphics.Color.WHITE else dotArgb
        style = Paint.Style.FILL
    }
    canvas.drawCircle(dotCx, dotCy, dotRadius, dotPaint)

    val textX = dotCx + dotRadius + dotGap
    val textY = top + (pillH - textH) / 2f - fm.ascent
    canvas.drawText(label, textX, textY, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}

/**
 * Translucent glowing circular cluster badge showing bold count + "phòng" sub-label
 * so users immediately recognize grouped listings vs individual white room pins.
 */
private fun createClusterBubbleDrawable(
    context: Context,
    count: Int,
    accentStartArgb: Int,
    accentEndArgb: Int
): Drawable {
    val d = context.resources.displayMetrics.density
    val coreSize = 48f * d
    val haloSize = 62f * d
    val bmpSize = haloSize.toInt().coerceAtLeast(1)

    val bitmap = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val cx = bmpSize / 2f
    val cy = bmpSize / 2f

    // Soft translucent ocean outer halo
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color(accentStartArgb).copy(alpha = 0.22f).toArgb()
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, haloSize / 2f, haloPaint)

    // Ocean gradient core with subtle elevation shadow
    val coreRadius = coreSize / 2f
    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            cx - coreRadius, cy - coreRadius,
            cx + coreRadius, cy + coreRadius,
            accentStartArgb, accentEndArgb, Shader.TileMode.CLAMP
        )
        style = Paint.Style.FILL
        setShadowLayer(4f * d, 0f, 2f * d, android.graphics.Color.argb(90, 2, 132, 199))
    }
    canvas.drawCircle(cx, cy, coreRadius, corePaint)

    // Crisp white rim
    val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2f * d
    }
    canvas.drawCircle(cx, cy, coreRadius, rimPaint)

    // Top line: bold count ("3")
    val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 15.5f * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    // Bottom line: crisp unit ("phòng")
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(235, 255, 255, 255)
        textSize = 8.5f * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    val countFm = countPaint.fontMetrics
    val subFm = subPaint.fontMetrics
    val countH = countFm.descent - countFm.ascent
    val subH = subFm.descent - subFm.ascent
    val totalH = countH + subH - 3f * d
    val startY = cy - totalH / 2f

    canvas.drawText(count.toString(), cx, startY - countFm.ascent, countPaint)
    canvas.drawText("phòng", cx, startY + countH - 3f * d - subFm.ascent, subPaint)

    return BitmapDrawable(context.resources, bitmap)
}

/**
 * Refined landmark anchor pin: radar halo + ocean dot + compact readable label pill below.
 */
private fun createAnchorLandmarkDrawable(
    context: Context,
    label: String,
    accentArgb: Int,
    pillBgArgb: Int,
    pillTextArgb: Int
): Drawable {
    val d = context.resources.displayMetrics.density
    val shortLabel = if (label.length > 22) label.take(20) + "…" else label

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = pillTextArgb
        textSize = 10.5f * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val textW = textPaint.measureText(shortLabel)
    val fm = textPaint.fontMetrics
    val textH = fm.descent - fm.ascent

    val haloRadius = 12f * d
    val pillW = textW + 14f * d
    val pillH = textH + 7f * d
    val gap = 4f * d
    val pad = 4f * d

    val bmpW = (maxOf(haloRadius * 2f, pillW) + pad * 2f).toInt().coerceAtLeast(1)
    val bmpH = (haloRadius * 2f + gap + pillH + pad * 2f).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    val cx = bmpW / 2f
    val dotCy = pad + haloRadius

    // Radar halo
    canvas.drawCircle(
        cx,
        dotCy,
        haloRadius,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color(accentArgb).copy(alpha = 0.22f).toArgb() }
    )
    // White ring
    canvas.drawCircle(
        cx,
        dotCy,
        7.5f * d,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    )
    // Ocean core
    canvas.drawCircle(
        cx,
        dotCy,
        5.2f * d,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
    )

    // Label pill directly underneath
    val pillTop = dotCy + haloRadius + gap
    val rect = RectF(cx - pillW / 2f, pillTop, cx + pillW / 2f, pillTop + pillH)
    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = pillBgArgb
        setShadowLayer(3f * d, 0f, 1.5f * d, android.graphics.Color.argb(60, 0, 0, 0))
    }
    canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, pillPaint)
    val textX = rect.left + (rect.width() - textW) / 2f
    val textY = rect.top + (rect.height() - textH) / 2f - fm.ascent
    canvas.drawText(shortLabel, textX, textY, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}

/**
 * Compact colored pill used for district average rent labels on the heatmap layer.
 */
private fun createCompactTagDrawable(
    context: Context,
    label: String,
    bgArgb: Int,
    fgArgb: Int
): Drawable {
    val d = context.resources.displayMetrics.density
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fgArgb
        textSize = 10.5f * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val textW = textPaint.measureText(label)
    val fm = textPaint.fontMetrics
    val textH = fm.descent - fm.ascent

    val padH = 8f * d
    val padV = 4f * d
    val bmpW = (textW + padH * 2f + 4f * d).toInt().coerceAtLeast(1)
    val bmpH = (textH + padV * 2f + 4f * d).toInt().coerceAtLeast(1)

    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val rect = RectF(2f * d, 2f * d, bmpW - 2f * d, bmpH - 2f * d)
    canvas.drawRoundRect(
        rect,
        rect.height() / 2f,
        rect.height() / 2f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgArgb }
    )
    canvas.drawText(
        label,
        rect.left + (rect.width() - textW) / 2f,
        rect.top + (rect.height() - textH) / 2f - fm.ascent,
        textPaint
    )
    return BitmapDrawable(context.resources, bitmap)
}

@Composable
private fun PinColorLegend(modifier: Modifier = Modifier) {
    HomieGlassPill(modifier = modifier, elevated = true) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(HomieTheme.tokens.success, "≥85% hợp")
            LegendDot(MaterialTheme.colorScheme.primary, "Có phòng")
            LegendDot(MaterialTheme.colorScheme.tertiary, "Tìm phòng")
        }
    }
}

@Composable
private fun PreviewMapPlaceholder(
    listingsCount: Int,
    onSearchAround: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        contentAlignment = Alignment.Center
    ) {
        HomieGlassCard {
            Text(
                text = "Bản đồ OpenStreetMap ($listingsCount phòng)",
                style = MaterialTheme.typography.titleSmall
            )
        }
        HomieGradientButton(
            text = "Tìm quanh đây ($listingsCount)",
            onClick = onSearchAround,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp)
        )
    }
}

@Composable
private fun SelectedListingPreviewCard(
    selected: ListingWithMeta,
    onClose: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listing = selected.listing
    val tokens = HomieTheme.tokens

    HomieGlassCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        shape = RoundedCornerShape(tokens.sheetCornerRadius),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.deckBackdropGradient),
                    contentAlignment = Alignment.Center
                ) {
                    val coverUrl = listing.imageUrls.firstOrNull()
                    if (coverUrl != null) {
                        HomieImage(
                            model = coverUrl,
                            contentDescription = listing.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Apartment,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ListingFormatters.formatVndPerMonth(listing.pricePerMonthVnd),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (selected.compatibility != null) {
                            HomieMatchBadge(percent = selected.compatibilityPercent)
                        }
                    }

                    Text(
                        text = listing.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        val distText = ListingFormatters.formatDistanceAndTime(
                            selected.distanceKm,
                            selected.estimatedMinutes
                        )
                        Text(
                            text = listOfNotNull(
                                "${listing.address}, ${listing.district}",
                                distText
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HomieIconGlassButton(
                    onClick = onClose,
                    contentDescription = "Đóng xem trước",
                    size = 34.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomieGlassButton(
                    text = if (selected.isSaved) "Đã lưu" else "Lưu tin",
                    onClick = onToggleSave,
                    leadingIcon = {
                        Icon(
                            imageVector = if (selected.isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = if (selected.isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                HomieGradientButton(
                    text = "Xem chi tiết",
                    onClick = onOpenDetail,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeatmapLegend(modifier: Modifier = Modifier) {
    HomieGlassCard(
        modifier = modifier,
        elevated = true,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Heatmap giá thuê",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            LegendDot(Color(0xFF059669), "< 3 tr / tháng")
            LegendDot(Color(0xFFD97706), "3 - 4.8 tr")
            LegendDot(Color(0xFFDC2626), "> 4.8 tr / tháng")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun heatmapColor(tier: DistrictPriceTier): Color = when (tier) {
    DistrictPriceTier.LOW -> Color(0xFF059669)
    DistrictPriceTier.MEDIUM -> Color(0xFFD97706)
    DistrictPriceTier.HIGH -> Color(0xFFDC2626)
}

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
        HomieAuroraBackground {
            MapViewContent(
                state = MapViewUiState(
                    isLoading = false,
                    listings = metas,
                    clusters = GeoUtils.clusterListings(metas, 13.5f),
                    heatmapCells = GeoUtils.districtPriceHeatmap(FakeListingsSeed.listings),
                    showHeatmap = true,
                    selectedListing = metas.first()
                ),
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
