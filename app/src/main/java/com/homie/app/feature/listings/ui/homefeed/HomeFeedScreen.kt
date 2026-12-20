package com.homie.app.feature.listings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.model.ListingType
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.EmptyStateAction
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingSortBy
import com.homie.app.feature.listings.model.ListingWithMeta
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import com.homie.app.feature.listings.ui.common.ListingCard
import com.homie.app.feature.listings.ui.common.ListingsScaffold
import com.homie.app.feature.matching.autopilot.AutopilotTabsHook
import com.homie.app.navigation.HomieRoutes

@Composable
fun HomeFeedScreen(onNavigate: (String) -> Unit) {
    val viewModel: HomeFeedViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AutopilotTabsHook(HomieRoutes.HOME_FEED, !state.isLoading, state.selectedType, viewModel::selectType)
    HomeFeedContent(
        state = state,
        onSelectType = viewModel::selectType,
        onSelectQuickPrice = viewModel::selectQuickPrice,
        onSelectDistrict = viewModel::selectDistrict,
        onSelectGender = viewModel::selectGender,
        onClearAdvancedFilter = viewModel::clearAdvancedFilter,
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
        onToggleSave = viewModel::toggleSave,
        onOpenListing = { id -> onNavigate(HomieRoutes.listingDetail(id)) },
        onCreateListing = {
            viewModel.prepareCreateNewListing()
            onNavigate(HomieRoutes.CREATE_EDIT_LISTING)
        },
        onOpenSearch = { onNavigate(HomieRoutes.SEARCH_FILTER) },
        onOpenMap = { onNavigate(HomieRoutes.MAP_VIEW) },
        onOpenMySaved = { onNavigate(HomieRoutes.MY_AND_SAVED_LISTINGS) },
        onOpenReportHistory = { onNavigate(HomieRoutes.REPORT_AND_HISTORY) },
        onOpenAiAssistant = { onNavigate(HomieRoutes.AI_ASSISTANT) },
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeFeedContent(
    state: HomeFeedUiState,
    onSelectType: (String) -> Unit,
    onSelectQuickPrice: (QuickPriceFilter) -> Unit,
    onSelectDistrict: (String?) -> Unit,
    onSelectGender: (String) -> Unit,
    onClearAdvancedFilter: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleSave: (String) -> Unit,
    onOpenListing: (String) -> Unit,
    onCreateListing: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenMySaved: () -> Unit,
    onOpenReportHistory: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit
) {
    var overflowMenuOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    ListingsScaffold(
        title = "Homie • Khám phá",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            IconButton(onClick = onOpenSearch) {
                Icon(Icons.Default.Search, contentDescription = "Tìm kiếm & Lọc")
            }
            IconButton(onClick = onOpenMap) {
                Icon(Icons.Default.Map, contentDescription = "Bản đồ")
            }
            Box {
                IconButton(onClick = { overflowMenuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Thêm tuỳ chọn")
                }
                DropdownMenu(
                    expanded = overflowMenuOpen,
                    onDismissRequest = { overflowMenuOpen = false }
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.Bookmarks, contentDescription = null) },
                        text = { Text("Tin của tôi & Đã lưu") },
                        onClick = {
                            overflowMenuOpen = false
                            onOpenMySaved()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                        text = { Text("Lịch sử xem & Báo cáo") },
                        onClick = {
                            overflowMenuOpen = false
                            onOpenReportHistory()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                        text = { Text("Trợ lý AI") },
                        onClick = {
                            overflowMenuOpen = false
                            onOpenAiAssistant()
                        }
                    )
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateListing,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Đăng tin") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val selectedTabIndex = if (state.selectedType == ListingType.HAS_ROOM) 0 else 1
            PrimaryTabRow(selectedTabIndex = selectedTabIndex) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { onSelectType(ListingType.HAS_ROOM) },
                    text = { Text("Có phòng – tìm người") }
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { onSelectType(ListingType.SEEKING_ROOM) },
                    text = { Text("Tìm phòng – tìm bạn") }
                )
            }

            QuickFilterBar(
                state = state,
                onSelectQuickPrice = onSelectQuickPrice,
                onSelectDistrict = onSelectDistrict,
                onSelectGender = onSelectGender,
                onClearAdvancedFilter = onClearAdvancedFilter
            )

            when {
                state.isLoading -> LoadingState()
                state.errorMessage != null -> ErrorState(message = state.errorMessage, onRetry = onRetry)
                state.visibleItems.isEmpty() -> EmptyState(
                    message = "Không tìm thấy tin đăng phù hợp với bộ lọc hiện tại.",
                    action = EmptyStateAction("Xóa bộ lọc", onClearAdvancedFilter)
                )
                else -> {
                    LaunchedEffect(listState, state.visibleItems.size, state.canLoadMore) {
                        if (!state.canLoadMore) return@LaunchedEffect
                        snapshotFlow {
                            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            lastVisible >= state.visibleItems.size - 2
                        }
                            .distinctUntilChanged()
                            .filter { it }
                            .collect { onLoadMore() }
                    }

                    val sortLabel = when (state.activeSortBy) {
                        ListingSortBy.PRICE_ASC -> "giá thấp → cao"
                        ListingSortBy.PRICE_DESC -> "giá cao → thấp"
                        ListingSortBy.NEWEST -> "mới nhất"
                        ListingSortBy.NEAREST -> "gần nhất"
                        else -> "tương thích & khoảng cách"
                    }

                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 88.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "feed_count") {
                                Text(
                                    text = "${state.totalMatchedCount} tin phù hợp • xếp hạng theo $sortLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(state.visibleItems, key = { it.listing.id }) { item ->
                                ListingCard(
                                    item = item,
                                    onClick = { onOpenListing(item.listing.id) },
                                    onToggleSave = { onToggleSave(item.listing.id) }
                                )
                            }
                            if (state.canLoadMore) {
                                item(key = "load_more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TextButton(onClick = onLoadMore) {
                                            Text("Tải thêm tin đăng")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickFilterBar(
    state: HomeFeedUiState,
    onSelectQuickPrice: (QuickPriceFilter) -> Unit,
    onSelectDistrict: (String?) -> Unit,
    onSelectGender: (String) -> Unit,
    onClearAdvancedFilter: () -> Unit
) {
    var districtMenuOpen by remember { mutableStateOf(false) }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.hasAdvancedFilter) {
            item(key = "adv_chip") {
                InputChip(
                    selected = true,
                    onClick = onClearAdvancedFilter,
                    label = { Text("Đang lọc nâng cao") },
                    trailingIcon = {
                        Icon(Icons.Default.Close, contentDescription = "Xóa lọc")
                    }
                )
            }
        }

        item(key = "district_chip") {
            Box {
                FilterChip(
                    selected = state.selectedDistrict != null,
                    onClick = { districtMenuOpen = true },
                    label = { Text(state.selectedDistrict ?: "Khu vực") }
                )
                DropdownMenu(
                    expanded = districtMenuOpen,
                    onDismissRequest = { districtMenuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Tất cả khu vực") },
                        onClick = {
                            districtMenuOpen = false
                            onSelectDistrict(null)
                        }
                    )
                    ListingCatalog.districts.forEach { district ->
                        DropdownMenuItem(
                            text = { Text(district) },
                            onClick = {
                                districtMenuOpen = false
                                onSelectDistrict(district)
                            }
                        )
                    }
                }
            }
        }

        items(QuickPriceFilter.entries, key = { it.name }) { price ->
            FilterChip(
                selected = state.quickPrice == price && price != QuickPriceFilter.ALL,
                onClick = {
                    val next = if (state.quickPrice == price) QuickPriceFilter.ALL else price
                    onSelectQuickPrice(next)
                },
                label = { Text(price.label) }
            )
        }

        item(key = "gender_female") {
            FilterChip(
                selected = state.selectedGender == "female",
                onClick = {
                    onSelectGender(if (state.selectedGender == "female") "any" else "female")
                },
                label = { Text("Ưu tiên Nữ") }
            )
        }

        item(key = "gender_male") {
            FilterChip(
                selected = state.selectedGender == "male",
                onClick = {
                    onSelectGender(if (state.selectedGender == "male") "any" else "male")
                },
                label = { Text("Ưu tiên Nam") }
            )
        }
    }
}

@Preview(name = "HomeFeed Light", showBackground = true)
@Preview(
    name = "HomeFeed Dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun HomeFeedPreview() {
    val sampleItems = FakeListingsSeed.listings.take(3).map { listing ->
        ListingWithMeta(
            listing = listing,
            owner = FakeDataset.userById(listing.ownerId),
            compatibility = CompatibilityBreakdown(88, emptyMap(), true),
            distanceKm = 1.4,
            estimatedMinutes = 4,
            isSaved = listing.id == "demo_listing"
        )
    }
    HomieTheme {
        Surface {
            HomeFeedContent(
                state = HomeFeedUiState(
                    isLoading = false,
                    visibleItems = sampleItems,
                    totalMatchedCount = sampleItems.size
                ),
                onSelectType = {},
                onSelectQuickPrice = {},
                onSelectDistrict = {},
                onSelectGender = {},
                onClearAdvancedFilter = {},
                onRefresh = {},
                onLoadMore = {},
                onToggleSave = {},
                onOpenListing = {},
                onCreateListing = {},
                onOpenSearch = {},
                onOpenMap = {},
                onOpenMySaved = {},
                onOpenReportHistory = {},
                onOpenAiAssistant = {},
                onRetry = {},
                onMessageShown = {}
            )
        }
    }
}
