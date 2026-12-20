package com.homie.app.feature.listings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.HomieSkeletonList
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassOverlaySheet
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassSearchBar
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieMatchBadge
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieSectionHeader
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.core.ui.theme.LocalBottomNavInset
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingSortBy
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.common.ListingCard
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.listings.ui.common.ListingTypeBadge
import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

@Composable
fun HomeFeedScreen(onNavigate: (String) -> Unit) {
    val viewModel: HomeFeedViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
    val bottomNavInset = LocalBottomNavInset.current
    val listState = rememberLazyListState()

    HomieScaffold(
        userMessage = state.userMessage,
        onMessageShown = onMessageShown
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            HomeGreetingHeader(
                onCreateListing = onCreateListing,
                onOpenMySaved = onOpenMySaved,
                onOpenReportHistory = onOpenReportHistory,
                onOpenAiAssistant = onOpenAiAssistant
            )

            HomieGlassSearchBar(
                placeholder = "Tìm quận, trường, mức giá...",
                onClick = onOpenSearch,
                modifier = Modifier.padding(horizontal = 16.dp),
                trailingActions = {
                    HomieGlassPill(
                        onClick = onOpenMap,
                        elevated = false
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = "Bản đồ",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Bản đồ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.hasAdvancedFilter) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable(role = Role.Button, onClick = onOpenSearch),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Bộ lọc nâng cao",
                            tint = if (state.hasAdvancedFilter) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            )

            val selectedTabIndex = if (state.selectedType == ListingType.HAS_ROOM) 0 else 1
            HomieSegmentedControl(
                options = listOf("Tìm Homie", "Tìm phòng"),
                selectedIndex = selectedTabIndex,
                onSelect = { index ->
                    onSelectType(if (index == 0) ListingType.HAS_ROOM else ListingType.SEEKING_ROOM)
                },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
            )

            QuickFilterBar(
                state = state,
                onSelectQuickPrice = onSelectQuickPrice,
                onSelectDistrict = onSelectDistrict,
                onSelectGender = onSelectGender,
                onClearAdvancedFilter = onClearAdvancedFilter
            )

            when {
                state.isLoading && state.visibleItems.isEmpty() -> {
                    HomieSkeletonList(count = 3)
                }
                state.errorMessage != null -> {
                    ErrorState(message = state.errorMessage, onRetry = onRetry)
                }
                state.visibleItems.isEmpty() -> {
                    EmptyState(
                        message = "Không tìm thấy tin đăng phù hợp với bộ lọc hiện tại.",
                        action = EmptyStateAction("Xóa bộ lọc", onClearAdvancedFilter)
                    )
                }
                else -> {
                    val featuredItems = remember(state.visibleItems) {
                        state.visibleItems.take(3)
                    }
                    LaunchedEffect(listState, state.visibleItems.size, state.canLoadMore) {
                        if (!state.canLoadMore) return@LaunchedEffect
                        snapshotFlow {
                            val totalItems = listState.layoutInfo.totalItemsCount
                            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            totalItems > 0 && lastVisible >= totalItems - 2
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
                                top = 6.dp,
                                bottom = bottomNavInset + 24.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (featuredItems.isNotEmpty()) {
                                item(key = "featured_header") {
                                    HomieSectionHeader(
                                        title = "Hợp gu nhất với bạn",
                                        actionLabel = "Bản đồ",
                                        onActionClick = onOpenMap,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }

                                item(key = "featured_carousel") {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(featuredItems, key = { "hero_${it.listing.id}" }) { item ->
                                            FeaturedHeroListingCard(
                                                item = item,
                                                onClick = { onOpenListing(item.listing.id) },
                                                onToggleSave = { onToggleSave(item.listing.id) }
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "all_listings_header") {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    HomieSectionHeader(title = "Tất cả tin đăng")
                                    Text(
                                        text = "${state.totalMatchedCount} tin phù hợp • xếp hạng theo $sortLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            items(state.visibleItems, key = { it.listing.id }) { item ->
                                ListingCard(
                                    item = item,
                                    onClick = { onOpenListing(item.listing.id) },
                                    onToggleSave = { onToggleSave(item.listing.id) },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            if (state.canLoadMore) {
                                item(key = "load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        HomieGlassButton(
                                            text = "Tải thêm tin đăng",
                                            onClick = onLoadMore
                                        )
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
private fun HomeGreetingHeader(
    onCreateListing: () -> Unit,
    onOpenMySaved: () -> Unit,
    onOpenReportHistory: () -> Unit,
    onOpenAiAssistant: () -> Unit
) {
    val tokens = HomieTheme.tokens
    var overflowExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "HOMIE • KHÁM PHÁ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Tìm phòng hợp gu",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Compact gradient "+ Đăng tin" pill
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(tokens.accentGradient)
                    .clickable(role = Role.Button, onClick = onCreateListing)
                    .padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Đăng tin",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            HomieIconGlassButton(
                onClick = onOpenAiAssistant,
                contentDescription = "Trợ lý AI",
                size = 40.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                HomieIconGlassButton(
                    onClick = { overflowExpanded = true },
                    contentDescription = "Tiện ích khác",
                    size = 40.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { overflowExpanded = false }
                ) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.Rounded.Bookmarks, contentDescription = null)
                        },
                        text = { Text("Tin của tôi & Đã lưu") },
                        onClick = {
                            overflowExpanded = false
                            onOpenMySaved()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.Rounded.History, contentDescription = null)
                        },
                        text = { Text("Lịch sử xem & Báo cáo") },
                        onClick = {
                            overflowExpanded = false
                            onOpenReportHistory()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        },
                        text = { Text("Trợ lý AI Homie") },
                        onClick = {
                            overflowExpanded = false
                            onOpenAiAssistant()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedHeroListingCard(
    item: ListingWithMeta,
    onClick: () -> Unit,
    onToggleSave: () -> Unit
) {
    val listing = item.listing
    val tokens = HomieTheme.tokens
    val shape = RoundedCornerShape(tokens.heroCornerRadius)

    Surface(
        onClick = onClick,
        modifier = Modifier
            .width(260.dp)
            .height(280.dp),
        shape = shape,
        color = tokens.deckStart,
        border = BorderStroke(1.dp, tokens.glassBorder),
        shadowElevation = if (tokens.isDark) 0.dp else 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.deckBackdropGradient)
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
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apartment,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = ListingCatalog.roomTypeLabel(listing.roomType),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Subtle dark vignette at bottom
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xD905121C))
                        )
                    )
            )

            // Top row: Match badge + dark bookmark pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.compatibility != null) {
                    HomieMatchBadge(percent = item.compatibilityPercent)
                } else {
                    ListingTypeBadge(type = listing.type)
                }

                HomieIconGlassButton(
                    onClick = onToggleSave,
                    contentDescription = if (item.isSaved) "Bỏ lưu" else "Lưu tin",
                    size = 38.dp,
                    darkOverlay = true
                ) {
                    Icon(
                        imageVector = if (item.isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        tint = if (item.isSaved) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Bottom frosted glass info sheet
            HomieGlassOverlaySheet(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(10.dp),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = listing.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${listing.district.ifBlank { listing.address }} · ${listing.areaSqm.toInt()} m²",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = ListingFormatters.formatVndPerMonth(listing.pricePerMonthVnd),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White,
                        maxLines = 1
                    )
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.hasAdvancedFilter) {
            item(key = "adv_chip") {
                HomieFilterChip(
                    label = "Xóa lọc nâng cao",
                    selected = true,
                    onClick = onClearAdvancedFilter,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Xóa lọc",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                )
            }
        }

        item(key = "district_chip") {
            Box {
                HomieFilterChip(
                    label = state.selectedDistrict ?: "Khu vực",
                    selected = state.selectedDistrict != null,
                    onClick = { districtMenuOpen = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = if (state.selectedDistrict != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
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
            val isSelected = state.quickPrice == price && price != QuickPriceFilter.ALL
            HomieFilterChip(
                label = price.label,
                selected = isSelected,
                onClick = {
                    val next = if (state.quickPrice == price) QuickPriceFilter.ALL else price
                    onSelectQuickPrice(next)
                }
            )
        }

        item(key = "gender_female") {
            HomieFilterChip(
                label = "Ưu tiên Nữ",
                selected = state.selectedGender == "female",
                onClick = {
                    onSelectGender(if (state.selectedGender == "female") "any" else "female")
                }
            )
        }

        item(key = "gender_male") {
            HomieFilterChip(
                label = "Ưu tiên Nam",
                selected = state.selectedGender == "male",
                onClick = {
                    onSelectGender(if (state.selectedGender == "male") "any" else "male")
                }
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
        HomieAuroraBackground {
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
