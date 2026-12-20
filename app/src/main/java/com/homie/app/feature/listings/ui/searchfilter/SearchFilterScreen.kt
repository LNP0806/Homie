package com.homie.app.feature.listings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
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
import com.homie.app.feature.listings.ui.common.ListingsScaffold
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

    ListingsScaffold(
        title = "Tìm kiếm & Bộ lọc nâng cao",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            IconButton(onClick = { showSaveDialog = true }) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Lưu bộ lọc")
            }
            TextButton(onClick = onResetCriteria) {
                Text("Đặt lại")
            }
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onOpenMapWithFilter) {
                        Icon(Icons.Default.Map, contentDescription = null)
                        Text(" Bản đồ")
                    }
                    Button(
                        onClick = onApplyToFeed,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Áp dụng (${state.matchingResults.size} tin)")
                    }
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
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "keyword") {
                        OutlinedTextField(
                            value = c.keyword,
                            onValueChange = onKeywordChange,
                            label = { Text("Từ khóa (địa chỉ, quận, tên trường, mô tả)") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (c.keyword.isNotEmpty()) {
                                    IconButton(onClick = { onKeywordChange("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Xóa")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    if (state.searchHistory.isNotEmpty()) {
                        item(key = "history") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Tìm kiếm gần đây", style = MaterialTheme.typography.labelLarge)
                                    TextButton(onClick = onClearHistory) {
                                        Icon(Icons.Default.DeleteSweep, contentDescription = null)
                                        Text(" Xóa lịch sử")
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.searchHistory, key = { it }) { kw ->
                                        AssistChip(
                                            onClick = { onKeywordChange(kw) },
                                            label = { Text(kw) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.savedFilters.isNotEmpty()) {
                        item(key = "saved_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Bộ lọc đã lưu", style = MaterialTheme.typography.labelLarge)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.savedFilters, key = { it.id }) { filter ->
                                        InputChip(
                                            selected = false,
                                            onClick = { onApplySavedFilter(filter) },
                                            label = { Text(filter.name) },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Xóa bộ lọc",
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clickable { onDeleteSavedFilter(filter.id) }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "price_slider") {
                        val maxPriceLabel = if (c.maxPriceVnd >= ListingFilterCriteria.DEFAULT_MAX_PRICE_VND) {
                            "${ListingFormatters.formatVndCompact(ListingFilterCriteria.DEFAULT_MAX_PRICE_VND)}+"
                        } else {
                            ListingFormatters.formatVndCompact(c.maxPriceVnd)
                        }
                        val sliderMin = (c.minPriceVnd / 1_000_000f).coerceIn(0f, 15f)
                        val sliderMax = (c.maxPriceVnd / 1_000_000f).coerceIn(sliderMin, 15f)
                        Column {
                            Text(
                                text = "Khoảng giá: ${ListingFormatters.formatVndCompact(c.minPriceVnd)} – $maxPriceLabel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium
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
                    }

                    item(key = "radius") {
                        val selectedAnchor = ListingCatalog.landmarks.firstOrNull {
                            it.name == c.centerLabel
                        } ?: ListingCatalog.defaultAnchor
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (c.radiusKm != null) {
                                        "Bán kính ${c.radiusKm.toInt()} km quanh ${c.centerLabel}"
                                    } else {
                                        "Lọc theo bán kính quanh trường/khu vực"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = c.radiusKm != null,
                                    onClick = {
                                        if (c.radiusKm != null) {
                                            onRadiusAnchorChange(null, null)
                                        } else {
                                            onRadiusAnchorChange(selectedAnchor, 5.0)
                                        }
                                    },
                                    label = { Text(if (c.radiusKm != null) "Đang bật" else "Bật bán kính") }
                                )
                            }
                            if (c.radiusKm != null) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(ListingCatalog.landmarks, key = { it.id }) { lm ->
                                        FilterChip(
                                            selected = lm.name == c.centerLabel,
                                            onClick = { onRadiusAnchorChange(lm, c.radiusKm) },
                                            label = { Text(lm.name) }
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

                    item(key = "districts") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Quận / Khu vực", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ListingCatalog.districts.forEach { d ->
                                    FilterChip(
                                        selected = d in c.districts,
                                        onClick = { onToggleDistrict(d) },
                                        label = { Text(d) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "room_types") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Loại chỗ ở", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ListingCatalog.roomTypes.forEach { (code, label) ->
                                    FilterChip(
                                        selected = code in c.roomTypes,
                                        onClick = { onToggleRoomType(code) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "amenities") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tiện ích", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ListingCatalog.amenities.forEach { a ->
                                    FilterChip(
                                        selected = a in c.amenities,
                                        onClick = { onToggleAmenity(a) },
                                        label = { Text(a) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "gender_and_compat") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Giới tính ưu tiên", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("any" to "Tất cả", "female" to "Nữ", "male" to "Nam").forEach { (code, label) ->
                                    FilterChip(
                                        selected = c.preferredGender == code,
                                        onClick = { onGenderChange(code) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            Text(
                                text = "Điểm tương thích tối thiểu: ${c.minCompatibilityPercent}%",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = c.minCompatibilityPercent.toFloat(),
                                onValueChange = { onMinCompatibilityChange(it.roundToInt()) },
                                valueRange = 0f..95f
                            )
                        }
                    }

                    item(key = "sort") {
                        val sorts = listOf(
                            ListingSortBy.RECOMMENDED to "Tương thích nhất",
                            ListingSortBy.PRICE_ASC to "Giá thấp → cao",
                            ListingSortBy.PRICE_DESC to "Giá cao → thấp",
                            ListingSortBy.NEWEST to "Mới nhất",
                            ListingSortBy.NEAREST to "Gần nhất"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Sắp xếp kết quả", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                sorts.forEach { (code, label) ->
                                    FilterChip(
                                        selected = c.sortBy == code,
                                        onClick = { onSortByChange(code) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "preview_header") {
                        HorizontalDivider()
                        Text(
                            text = "Xem nhanh kết quả (${state.matchingResults.size} tin khớp)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 8.dp)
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
            title = { Text("Lưu bộ lọc yêu thích") },
            text = {
                OutlinedTextField(
                    value = filterName,
                    onValueChange = { filterName = it },
                    label = { Text("Tên bộ lọc") },
                    placeholder = { Text("VD: Phòng Q5 dưới 4 triệu") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = filterName.isNotBlank(),
                    onClick = {
                        onSaveFilter(filterName.trim())
                        showSaveDialog = false
                    }
                ) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Hủy") }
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
        Surface {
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
