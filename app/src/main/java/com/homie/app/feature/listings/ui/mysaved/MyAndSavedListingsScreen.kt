package com.homie.app.feature.listings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.EmptyStateAction
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.common.ListingCard
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.listings.ui.common.ListingStatusBadge
import com.homie.app.feature.listings.ui.common.ListingTypeBadge
import com.homie.app.feature.listings.ui.common.ListingsScaffold
import com.homie.app.feature.matching.autopilot.AutopilotTabsHook
import com.homie.app.navigation.HomieRoutes

@Composable
fun MyAndSavedListingsScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val viewModel: MyAndSavedListingsViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AutopilotTabsHook(HomieRoutes.MY_AND_SAVED_LISTINGS, !state.isLoading, state.selectedTab.name.lowercase()) {
        viewModel.selectTab(MySavedMainTab.valueOf(it.uppercase()))
    }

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

    ListingsScaffold(
        title = "Tin của tôi & Đã lưu",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateNew) {
                Icon(Icons.Default.Add, contentDescription = "Tạo tin mới")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val tabIdx = if (state.selectedTab == MySavedMainTab.MY_LISTINGS) 0 else 1
            PrimaryTabRow(selectedTabIndex = tabIdx) {
                Tab(
                    selected = tabIdx == 0,
                    onClick = { onSelectTab(MySavedMainTab.MY_LISTINGS) },
                    text = { Text("Tin của tôi (${state.myListings.size})") }
                )
                Tab(
                    selected = tabIdx == 1,
                    onClick = { onSelectTab(MySavedMainTab.SAVED_LISTINGS) },
                    text = { Text("Đã lưu (${state.savedListings.size})") }
                )
            }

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
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Xóa tin đăng?") },
            text = { Text("Hành động này không thể hoàn tác. Bạn chắc chắn muốn xóa tin đăng này?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteListing(targetId)
                        pendingDeleteId = null
                    }
                ) { Text("Xóa") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Hủy") }
            }
        )
    }

    editingNoteTarget?.let { (listingId, currentNote) ->
        var noteText by remember(listingId) { mutableStateOf(currentNote) }
        AlertDialog(
            onDismissRequest = { editingNoteTarget = null },
            title = { Text("Ghi chú riêng cho tin") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Ghi chú (chỉ mình bạn thấy)") },
                    placeholder = { Text("VD: Gần trường, hẹn xem thứ 7...") },
                    minLines = 2
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSavedNote(listingId, noteText)
                        editingNoteTarget = null
                    }
                ) { Text("Lưu ghi chú") }
            },
            dismissButton = {
                TextButton(onClick = { editingNoteTarget = null }) { Text("Hủy") }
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(statuses, key = { it }) { status ->
                val count = state.statusCounts[status] ?: 0
                FilterChip(
                    selected = state.selectedStatusFilter == status,
                    onClick = { onSelectStatusFilter(status) },
                    label = { Text("${ListingFormatters.formatStatusLabel(status)} ($count)") }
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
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
    var menuExpanded by remember { mutableStateOf(false) }
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = ListingFormatters.formatVndPerMonth(listing.pricePerMonthVnd),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${listing.viewCount} xem • ${listing.saveCount} lưu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sửa", maxLines = 1)
                }
                if (listing.status == ListingStatus.ACTIVE) {
                    OutlinedButton(
                        onClick = onRenew,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gia hạn", maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onActivate,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đăng lại", maxLines = 1)
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Tùy chọn tin đăng")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (listing.status == ListingStatus.ACTIVE) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
                                text = { Text("Ẩn tin") },
                                onClick = {
                                    menuExpanded = false
                                    onHide()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                                text = { Text("Đánh dấu đã tìm được") },
                                onClick = {
                                    menuExpanded = false
                                    onMarkMatched()
                                }
                            )
                        }
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            text = { Text("Xóa tin đăng", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.listing.id }) { item ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ListingCard(
                    item = item,
                    onClick = { onOpenListing(item.listing.id) },
                    onToggleSave = { onRemoveSaved(item.listing.id) }
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.savedNote.ifBlank { "Chưa có ghi chú riêng" },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { onEditNote(item.listing.id, item.savedNote) }) {
                            Icon(Icons.Default.EditNote, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ghi chú")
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
        Surface {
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
