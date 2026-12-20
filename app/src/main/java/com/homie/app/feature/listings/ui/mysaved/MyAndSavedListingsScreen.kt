package com.homie.app.feature.listings.ui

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.EmptyStateAction
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.common.ListingCard
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.listings.ui.common.ListingStatusBadge
import com.homie.app.feature.listings.ui.common.ListingTypeBadge
import com.homie.app.navigation.HomieRoutes

@Composable
fun MyAndSavedListingsScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val viewModel: MyAndSavedListingsViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    MyAndSavedListingsContent(
        state = state,
        onBack = onBack,
        onSelectTab = viewModel::selectTab,
        onSelectStatusFilter = viewModel::selectStatusFilter,
        onOpenListing = { id -> onNavigate(HomieRoutes.listingDetail(id)) },
        onCreateNew = {
            viewModel.prepareCreateNew()
            onNavigate(HomieRoutes.CREATE_EDIT_LISTING)
        },
        onEditListing = { id ->
            viewModel.prepareEdit(id)
            onNavigate(HomieRoutes.CREATE_EDIT_LISTING)
        },
        onHideListing = viewModel::hideListing,
        onActivateListing = viewModel::activateListing,
        onRenewListing = viewModel::renewListing,
        onMarkMatched = viewModel::markMatched,
        onDeleteListing = viewModel::deleteListing,
        onUpdateSavedNote = viewModel::updateSavedNote,
        onRemoveSaved = viewModel::removeSaved,
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown
    )
}

@Composable
internal fun MyAndSavedListingsContent(
    state: MyAndSavedListingsUiState,
    onBack: () -> Unit,
    onSelectTab: (MySavedMainTab) -> Unit,
    onSelectStatusFilter: (String) -> Unit,
    onOpenListing: (String) -> Unit,
    onCreateNew: () -> Unit,
    onEditListing: (String) -> Unit,
    onHideListing: (String) -> Unit,
    onActivateListing: (String) -> Unit,
    onRenewListing: (String) -> Unit,
    onMarkMatched: (String) -> Unit,
    onDeleteListing: (String) -> Unit,
    onUpdateSavedNote: (String, String) -> Unit,
    onRemoveSaved: (String) -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit
) {
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var editingNoteTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    val tokens = HomieTheme.tokens

    HomieScaffold(
        title = "Tin của tôi & Đã lưu",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            HomieIconGlassButton(
                onClick = onCreateNew,
                contentDescription = "Tạo tin mới",
                size = 40.dp,
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val tabIdx = if (state.selectedTab == MySavedMainTab.MY_LISTINGS) 0 else 1
            HomieSegmentedControl(
                options = listOf(
                    "Tin của tôi (${state.myListings.size})",
                    "Đã lưu (${state.savedListings.size})"
                ),
                selectedIndex = tabIdx,
                onSelect = { index ->
                    onSelectTab(if (index == 0) MySavedMainTab.MY_LISTINGS else MySavedMainTab.SAVED_LISTINGS)
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            when {
                state.isLoading -> LoadingState()
                state.errorMessage != null -> ErrorState(message = state.errorMessage, onRetry = onRetry)
                state.selectedTab == MySavedMainTab.MY_LISTINGS -> {
                    MyListingsTab(
                        state = state,
                        onSelectStatusFilter = onSelectStatusFilter,
                        onOpenListing = onOpenListing,
                        onCreateNew = onCreateNew,
                        onEditListing = onEditListing,
                        onHideListing = onHideListing,
                        onActivateListing = onActivateListing,
                        onRenewListing = onRenewListing,
                        onMarkMatched = onMarkMatched,
                        onRequestDelete = { pendingDeleteId = it }
                    )
                }
                else -> {
                    SavedListingsTab(
                        items = state.savedListings,
                        onOpenListing = onOpenListing,
                        onEditNote = { id, currentNote -> editingNoteTarget = id to currentNote },
                        onRemoveSaved = onRemoveSaved
                    )
                }
            }
        }
    }

    pendingDeleteId?.let { targetId ->
        HomieConfirmDialog(
            title = "Xóa tin đăng?",
            message = "Hành động này không thể hoàn tác. Bạn chắc chắn muốn xóa tin đăng này?",
            confirmLabel = "Xóa",
            dismissLabel = "Hủy",
            isDestructive = true,
            onConfirm = {
                onDeleteListing(targetId)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }

    editingNoteTarget?.let { (listingId, currentNote) ->
        var noteText by remember(listingId) { mutableStateOf(currentNote) }
        AlertDialog(
            onDismissRequest = { editingNoteTarget = null },
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            title = { Text("Ghi chú riêng cho tin", style = MaterialTheme.typography.titleLarge) },
            text = {
                HomieGlassTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = "Ghi chú (chỉ mình bạn thấy)",
                    placeholder = "VD: Gần trường, hẹn xem thứ 7...",
                    singleLine = false,
                    minLines = 2
                )
            },
            confirmButton = {
                HomieGradientButton(
                    text = "Lưu ghi chú",
                    onClick = {
                        onUpdateSavedNote(listingId, noteText)
                        editingNoteTarget = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { editingNoteTarget = null }) {
                    Text("Hủy", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

@Composable
private fun MyListingsTab(
    state: MyAndSavedListingsUiState,
    onSelectStatusFilter: (String) -> Unit,
    onOpenListing: (String) -> Unit,
    onCreateNew: () -> Unit,
    onEditListing: (String) -> Unit,
    onHideListing: (String) -> Unit,
    onActivateListing: (String) -> Unit,
    onRenewListing: (String) -> Unit,
    onMarkMatched: (String) -> Unit,
    onRequestDelete: (String) -> Unit
) {
    val statuses = listOf(
        ListingStatus.ACTIVE,
        ListingStatus.DRAFT,
        ListingStatus.HIDDEN,
        ListingStatus.MATCHED
    )

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(statuses, key = { it }) { status ->
                val count = state.statusCounts[status] ?: 0
                HomieFilterChip(
                    label = "${ListingFormatters.formatStatusLabel(status)} ($count)",
                    selected = state.selectedStatusFilter == status,
                    onClick = { onSelectStatusFilter(status) }
                )
            }
        }

        val items = state.visibleMyListings
        if (items.isEmpty()) {
            EmptyState(
                message = "Chưa có tin ở trạng thái \"${ListingFormatters.formatStatusLabel(state.selectedStatusFilter)}\".",
                action = EmptyStateAction("Tạo tin mới", onCreateNew)
            )
        } else {
            LazyColumn(
                modifier = Modifier.navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items, key = { it.listing.id }) { item ->
                    MyListingManagementCard(
                        item = item,
                        onOpen = { onOpenListing(item.listing.id) },
                        onEdit = { onEditListing(item.listing.id) },
                        onHide = { onHideListing(item.listing.id) },
                        onActivate = { onActivateListing(item.listing.id) },
                        onRenew = { onRenewListing(item.listing.id) },
                        onMarkMatched = { onMarkMatched(item.listing.id) },
                        onDelete = { onRequestDelete(item.listing.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyListingManagementCard(
    item: ListingWithMeta,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onHide: () -> Unit,
    onActivate: () -> Unit,
    onRenew: () -> Unit,
    onMarkMatched: () -> Unit,
    onDelete: () -> Unit
) {
    val listing = item.listing
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ListingTypeBadge(type = listing.type)
                    ListingStatusBadge(status = listing.status)
                }
                Text(
                    text = ListingFormatters.formatDate(listing.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = listing.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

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
                Text(
                    text = "${listing.viewCount} xem • ${listing.saveCount} lưu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassActionPill(
                    icon = Icons.Rounded.Edit,
                    label = "Sửa",
                    onClick = onEdit
                )
                if (listing.status == ListingStatus.ACTIVE) {
                    GlassActionPill(
                        icon = Icons.Rounded.Refresh,
                        label = "Gia hạn",
                        onClick = onRenew
                    )
                    GlassActionPill(
                        icon = Icons.Rounded.VisibilityOff,
                        label = "Ẩn",
                        onClick = onHide
                    )
                    GlassActionPill(
                        icon = Icons.Rounded.CheckCircle,
                        label = "Đã tìm được",
                        tint = MaterialTheme.colorScheme.secondary,
                        onClick = onMarkMatched
                    )
                } else {
                    GlassActionPill(
                        icon = Icons.Rounded.Visibility,
                        label = "Đăng lại",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onActivate
                    )
                }
                GlassActionPill(
                    icon = Icons.Rounded.Delete,
                    label = "Xóa",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun GlassActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    HomieGlassPill(
        onClick = onClick,
        elevated = true
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint
            )
        }
    }
}

@Composable
private fun SavedListingsTab(
    items: List<ListingWithMeta>,
    onOpenListing: (String) -> Unit,
    onEditNote: (String, String) -> Unit,
    onRemoveSaved: (String) -> Unit
) {
    if (items.isEmpty()) {
        EmptyState(message = "Bạn chưa lưu tin đăng nào.")
        return
    }
    LazyColumn(
        modifier = Modifier.navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(items, key = { it.listing.id }) { item ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ListingCard(
                    item = item,
                    onClick = { onOpenListing(item.listing.id) },
                    onToggleSave = { onRemoveSaved(item.listing.id) }
                )
                HomieGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.savedNote.ifBlank { "Chưa có ghi chú riêng" },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassActionPill(
                                icon = Icons.Rounded.EditNote,
                                label = "Ghi chú",
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = { onEditNote(item.listing.id, item.savedNote) }
                            )
                            GlassActionPill(
                                icon = Icons.Rounded.BookmarkRemove,
                                label = "Bỏ lưu",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                onClick = { onRemoveSaved(item.listing.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "MyAndSaved Light", showBackground = true)
@Preview(
    name = "MyAndSaved Dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun MyAndSavedPreview() {
    val mySamples = FakeListingsSeed.listings
        .filter { it.ownerId == "demo_me" }
        .map { ListingWithMeta(listing = it) }
    HomieTheme {
        HomieAuroraBackground {
            MyAndSavedListingsContent(
                state = MyAndSavedListingsUiState(
                    isLoading = false,
                    myListings = mySamples,
                    statusCounts = mapOf(
                        ListingStatus.ACTIVE to 1,
                        ListingStatus.DRAFT to 1,
                        ListingStatus.HIDDEN to 1,
                        ListingStatus.MATCHED to 1
                    )
                ),
                onBack = {},
                onSelectTab = {},
                onSelectStatusFilter = {},
                onOpenListing = {},
                onCreateNew = {},
                onEditListing = {},
                onHideListing = {},
                onActivateListing = {},
                onRenewListing = {},
                onMarkMatched = {},
                onDeleteListing = {},
                onUpdateSavedNote = { _, _ -> },
                onRemoveSaved = {},
                onRetry = {},
                onMessageShown = {}
            )
        }
    }
}
