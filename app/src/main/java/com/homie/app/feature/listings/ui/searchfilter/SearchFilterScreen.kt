package com.homie.app.feature.listings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieSectionHeader
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.model.HcmLandmark
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.ListingSortBy
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.model.SavedFilter
import com.homie.app.feature.listings.ui.common.ListingCard
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.matching.autopilot.LocalAutopilotCommandBus
import com.homie.app.feature.matching.autopilot.SearchCommandHandler
import com.homie.app.navigation.HomieRoutes
import kotlin.math.roundToInt

@Composable
fun SearchFilterScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val viewModel: SearchFilterViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bus = LocalAutopilotCommandBus.current
    // While composed, the chat autopilot may fill this filter through the view model.
    DisposableEffect(bus, viewModel) {
        val owner = Any()
        bus?.registerScreen(
            owner,
            HomieRoutes.SEARCH_FILTER,
            SearchCommandHandler(
                ready = { viewModel.uiState.value.let { !it.isLoading && it.errorMessage == null } },
                criteria = { viewModel.uiState.value.criteria },
                resultCount = { viewModel.uiState.value.matchingResults.size },
                apply = viewModel::applyCriteria
            )
        )
        onDispose { bus?.unregisterScreen(owner) }
    }

    SearchFilterContent(
        state = state,
        onBack = onBack,
        onKeywordChange = viewModel::onKeywordChange,
        onPriceRangeChange = viewModel::setPriceRange,
        onToggleDistrict = viewModel::toggleDistrict,
        onToggleRoomType = viewModel::toggleRoomType,
        onToggleAmenity = viewModel::toggleAmenity,
        onGenderChange = viewModel::setPreferredGender,
        onMinCompatibilityChange = viewModel::setMinCompatibility,
        onSortByChange = viewModel::setSortBy,
        onRadiusAnchorChange = viewModel::setRadiusAnchor,
        onApplySavedFilter = viewModel::applySavedFilter,
        onSaveFilter = viewModel::saveCurrentFilter,
        onDeleteSavedFilter = viewModel::deleteSavedFilter,
        onClearHistory = viewModel::clearSearchHistory,
        onResetCriteria = viewModel::resetCriteria,
        onApplyToFeed = {
            viewModel.commitFilterToSession()
            onBack()
        },
        onOpenMapWithFilter = {
            viewModel.commitFilterToSession()
            onNavigate(HomieRoutes.MAP_VIEW)
        },
        onOpenListing = { id -> onNavigate(HomieRoutes.listingDetail(id)) },
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchFilterContent(
    state: SearchFilterUiState,
    onBack: () -> Unit,
    onKeywordChange: (String) -> Unit,
    onPriceRangeChange: (Long, Long) -> Unit,
    onToggleDistrict: (String) -> Unit,
    onToggleRoomType: (String) -> Unit,
    onToggleAmenity: (String) -> Unit,
    onGenderChange: (String) -> Unit,
    onMinCompatibilityChange: (Int) -> Unit,
    onSortByChange: (String) -> Unit,
    onRadiusAnchorChange: (HcmLandmark?, Double?) -> Unit,
    onApplySavedFilter: (SavedFilter) -> Unit,
    onSaveFilter: (String) -> Unit,
    onDeleteSavedFilter: (String) -> Unit,
    onClearHistory: () -> Unit,
    onResetCriteria: () -> Unit,
    onApplyToFeed: () -> Unit,
    onOpenMapWithFilter: () -> Unit,
    onOpenListing: (String) -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    val tokens = HomieTheme.tokens

    HomieScaffold(
        title = "Tìm kiếm & Bộ lọc",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            HomieIconGlassButton(
                onClick = { showSaveDialog = true },
                contentDescription = "Lưu bộ lọc",
                size = 40.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            TextButton(onClick = onResetCriteria) {
                Text("Đặt lại", style = MaterialTheme.typography.labelLarge)
            }
        },
        bottomBar = {
            Surface(
                color = tokens.glassSurfaceElevated,
                border = BorderStroke(1.dp, tokens.glassBorder),
                shadowElevation = if (tokens.isDark) 0.dp else 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomieGlassButton(
                        text = "Bản đồ",
                        onClick = onOpenMapWithFilter,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    HomieGradientButton(
                        text = "Áp dụng (${state.matchingResults.size} tin)",
                        onClick = onApplyToFeed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.errorMessage != null -> ErrorState(state.errorMessage, onRetry, Modifier.padding(padding))
            else -> {
                val c = state.criteria
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "keyword") {
                        HomieGlassTextField(
                            value = c.keyword,
                            onValueChange = onKeywordChange,
                            label = "Từ khóa (địa chỉ, quận, trường, mô tả)",
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (c.keyword.isNotEmpty()) {
                                    IconButton(onClick = { onKeywordChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Xóa")
                                    }
                                }
                            },
                            singleLine = true
                        )
                    }

                    if (state.searchHistory.isNotEmpty()) {
                        item(key = "history") {
                            HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tìm kiếm gần đây",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        TextButton(onClick = onClearHistory) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteSweep,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(" Xóa lịch sử", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(state.searchHistory, key = { it }) { kw ->
                                            HomieGlassPill(
                                                onClick = { onKeywordChange(kw) },
                                                elevated = true
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.History,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Text(kw, style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.savedFilters.isNotEmpty()) {
                        item(key = "saved_filters") {
                            HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Bộ lọc đã lưu",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(state.savedFilters, key = { it.id }) { filter ->
                                            HomieGlassPill(
                                                onClick = { onApplySavedFilter(filter) },
                                                elevated = true
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = filter.name,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Xóa bộ lọc",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clickable { onDeleteSavedFilter(filter.id) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "price_and_radius") {
                        val selectedAnchor = ListingCatalog.landmarks.firstOrNull {
                            it.name == c.centerLabel
                        } ?: ListingCatalog.defaultAnchor

                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                val maxPriceLabel = if (c.maxPriceVnd >= ListingFilterCriteria.DEFAULT_MAX_PRICE_VND) {
                                    "${ListingFormatters.formatVndCompact(ListingFilterCriteria.DEFAULT_MAX_PRICE_VND)}+"
                                } else {
                                    ListingFormatters.formatVndCompact(c.maxPriceVnd)
                                }
                                val sliderMin = (c.minPriceVnd / 1_000_000f).coerceIn(0f, 15f)
                                val sliderMax = (c.maxPriceVnd / 1_000_000f).coerceIn(sliderMin, 15f)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Khoảng giá: ${ListingFormatters.formatVndCompact(c.minPriceVnd)} – $maxPriceLabel",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    RangeSlider(
                                        value = sliderMin..sliderMax,
                                        onValueChange = { range ->
                                            val minVnd = (range.start * 2).roundToInt() * 500_000L
                                            val maxVnd = (range.endInclusive * 2).roundToInt() * 500_000L
                                            onPriceRangeChange(minVnd, maxVnd.coerceAtLeast(minVnd))
                                        },
                                        valueRange = 0f..15f
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (c.radiusKm != null) {
                                            "Bán kính ${c.radiusKm.toInt()} km quanh ${c.centerLabel}"
                                        } else {
                                            "Lọc bán kính quanh trường/khu vực"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    HomieFilterChip(
                                        label = if (c.radiusKm != null) "Đang bật" else "Bật bán kính",
                                        selected = c.radiusKm != null,
                                        onClick = {
                                            if (c.radiusKm != null) {
                                                onRadiusAnchorChange(null, null)
                                            } else {
                                                onRadiusAnchorChange(selectedAnchor, 5.0)
                                            }
                                        }
                                    )
                                }

                                if (c.radiusKm != null) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(ListingCatalog.landmarks, key = { it.id }) { lm ->
                                            HomieFilterChip(
                                                label = lm.name,
                                                selected = lm.name == c.centerLabel,
                                                onClick = { onRadiusAnchorChange(lm, c.radiusKm) }
                                            )
                                        }
                                    }
                                    Slider(
                                        value = c.radiusKm.toFloat(),
                                        onValueChange = { km ->
                                            onRadiusAnchorChange(selectedAnchor, km.roundToInt().toDouble())
                                        },
                                        valueRange = 1f..20f
                                    )
                                }
                            }
                        }
                    }

                    item(key = "districts") {
                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Quận / Khu vực", style = MaterialTheme.typography.titleSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ListingCatalog.districts.forEach { d ->
                                        HomieFilterChip(
                                            label = d,
                                            selected = d in c.districts,
                                            onClick = { onToggleDistrict(d) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "room_types_and_amenities") {
                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Loại chỗ ở", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ListingCatalog.roomTypes.forEach { (code, label) ->
                                            HomieFilterChip(
                                                label = label,
                                                selected = code in c.roomTypes,
                                                onClick = { onToggleRoomType(code) }
                                            )
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Tiện ích", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ListingCatalog.amenities.forEach { a ->
                                            HomieFilterChip(
                                                label = a,
                                                selected = a in c.amenities,
                                                onClick = { onToggleAmenity(a) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "gender_compat_sort") {
                        val sorts = listOf(
                            ListingSortBy.RECOMMENDED to "Tương thích nhất",
                            ListingSortBy.PRICE_ASC to "Giá thấp → cao",
                            ListingSortBy.PRICE_DESC to "Giá cao → thấp",
                            ListingSortBy.NEWEST to "Mới nhất",
                            ListingSortBy.NEAREST to "Gần nhất"
                        )
                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Giới tính ưu tiên", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("any" to "Tất cả", "female" to "Nữ", "male" to "Nam").forEach { (code, label) ->
                                            HomieFilterChip(
                                                label = label,
                                                selected = c.preferredGender == code,
                                                onClick = { onGenderChange(code) }
                                            )
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Điểm tương thích tối thiểu: ${c.minCompatibilityPercent}%",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Slider(
                                        value = c.minCompatibilityPercent.toFloat(),
                                        onValueChange = { onMinCompatibilityChange(it.roundToInt()) },
                                        valueRange = 0f..95f
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Sắp xếp kết quả", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        sorts.forEach { (code, label) ->
                                            HomieFilterChip(
                                                label = label,
                                                selected = c.sortBy == code,
                                                onClick = { onSortByChange(code) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "preview_header") {
                        HomieSectionHeader(
                            title = "Xem nhanh (${state.matchingResults.size} tin khớp)",
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    items(state.matchingResults.take(5), key = { it.listing.id }) { item ->
                        ListingCard(
                            item = item,
                            onClick = { onOpenListing(item.listing.id) },
                            onToggleSave = {},
                            showSaveButton = false
                        )
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var filterName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            title = { Text("Lưu bộ lọc yêu thích", style = MaterialTheme.typography.titleLarge) },
            text = {
                HomieGlassTextField(
                    value = filterName,
                    onValueChange = { filterName = it },
                    label = "Tên bộ lọc",
                    placeholder = "VD: Phòng Q5 dưới 4 triệu",
                    singleLine = true
                )
            },
            confirmButton = {
                HomieGradientButton(
                    text = "Lưu",
                    enabled = filterName.isNotBlank(),
                    onClick = {
                        onSaveFilter(filterName.trim())
                        showSaveDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Hủy", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

@Preview(name = "SearchFilter Light", showBackground = true)
@Preview(
    name = "SearchFilter Dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun SearchFilterPreview() {
    HomieTheme {
        HomieAuroraBackground {
            SearchFilterContent(
                state = SearchFilterUiState(
                    isLoading = false,
                    criteria = ListingFilterCriteria(districts = listOf("Quận 5")),
                    savedFilters = FakeListingsSeed.savedFilters,
                    searchHistory = FakeListingsSeed.searchHistory,
                    matchingResults = FakeListingsSeed.listings.take(2).map { ListingWithMeta(it) }
                ),
                onBack = {},
                onKeywordChange = {},
                onPriceRangeChange = { _, _ -> },
                onToggleDistrict = {},
                onToggleRoomType = {},
                onToggleAmenity = {},
                onGenderChange = {},
                onMinCompatibilityChange = {},
                onSortByChange = {},
                onRadiusAnchorChange = { _, _ -> },
                onApplySavedFilter = {},
                onSaveFilter = {},
                onDeleteSavedFilter = {},
                onClearHistory = {},
                onResetCriteria = {},
                onApplyToFeed = {},
                onOpenMapWithFilter = {},
                onOpenListing = {},
                onRetry = {},
                onMessageShown = {}
            )
        }
    }
}
