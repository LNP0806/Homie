package com.homie.app.feature.listings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.listings.ui.common.ListingsScaffold
import com.homie.app.feature.listings.ui.common.ScamWarningBanner
import com.homie.app.feature.matching.autopilot.AutopilotTabsHook
import com.homie.app.navigation.HomieRoutes

@Composable
fun ReportAndHistoryScreen(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val viewModel: ReportAndHistoryViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AutopilotTabsHook(HomieRoutes.REPORT_AND_HISTORY, !state.isLoading, state.selectedTab.name.lowercase()) {
        viewModel.selectTab(ReportHistoryTab.valueOf(it.uppercase()))
    }

    val evidencePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addEvidenceUris(uris.map { it.toString() })
        }
    }

    ReportAndHistoryContent(
        state = state,
        onBack = onBack,
        onOpenListing = { id -> onNavigate(HomieRoutes.listingDetail(id)) },
        onSelectTab = viewModel::selectTab,
        onRemoveHistoryEntry = viewModel::removeHistoryEntry,
        onClearHistory = viewModel::clearHistory,
        onSelectListingToReport = viewModel::selectListingToReport,
        onSelectReason = viewModel::selectReason,
        onDescriptionChange = viewModel::onDescriptionChange,
        onPickEvidence = {
            evidencePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onRemoveEvidence = viewModel::removeEvidenceUri,
        onSubmitReport = viewModel::submitReport,
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown
    )
}

@Composable
internal fun ReportAndHistoryContent(
    state: ReportAndHistoryUiState,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit = {},
    onSelectTab: (ReportHistoryTab) -> Unit,
    onRemoveHistoryEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectListingToReport: (String) -> Unit,
    onSelectReason: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPickEvidence: () -> Unit,
    onRemoveEvidence: (String) -> Unit,
    onSubmitReport: () -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }

    ListingsScaffold(
        title = "Báo cáo & Lịch sử xem",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            if (state.selectedTab == ReportHistoryTab.VIEW_HISTORY && state.historyItems.isNotEmpty()) {
                IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Xóa tất cả lịch sử")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val tabIdx = if (state.selectedTab == ReportHistoryTab.VIEW_HISTORY) 0 else 1
            PrimaryTabRow(selectedTabIndex = tabIdx) {
                Tab(
                    selected = tabIdx == 0,
                    onClick = { onSelectTab(ReportHistoryTab.VIEW_HISTORY) },
                    text = { Text("Đã xem (${state.historyItems.size})") }
                )
                Tab(
                    selected = tabIdx == 1,
                    onClick = { onSelectTab(ReportHistoryTab.REPORT_LISTING) },
                    text = { Text("Báo cáo (${state.myReports.size})") }
                )
            }

            when {
                state.isLoading -> LoadingState()
                state.errorMessage != null -> ErrorState(state.errorMessage, onRetry)
                state.selectedTab == ReportHistoryTab.VIEW_HISTORY -> {
                    ViewHistoryTabContent(
                        items = state.historyItems,
                        onOpenListing = onOpenListing,
                        onRemoveEntry = onRemoveHistoryEntry,
                        onReportItem = { listingId ->
                            onSelectListingToReport(listingId)
                            onSelectTab(ReportHistoryTab.REPORT_LISTING)
                        }
                    )
                }
                else -> {
                    ReportListingTabContent(
                        state = state,
                        onSelectListingToReport = onSelectListingToReport,
                        onSelectReason = onSelectReason,
                        onDescriptionChange = onDescriptionChange,
                        onPickEvidence = onPickEvidence,
                        onRemoveEvidence = onRemoveEvidence,
                        onSubmitReport = onSubmitReport
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Xóa toàn bộ lịch sử xem?") },
            text = { Text("Danh sách các tin bạn đã xem gần đây sẽ bị xóa.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        confirmClear = false
                    }
                ) { Text("Xóa hết") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun ViewHistoryTabContent(
    items: List<ViewHistoryItem>,
    onOpenListing: (String) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onReportItem: (String) -> Unit
) {
    if (items.isEmpty()) {
        EmptyState(message = "Bạn chưa xem tin đăng nào gần đây.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.listing.id }) { entry ->
            val listing = entry.listing
            Card(
                onClick = { onOpenListing(listing.id) },
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (listing.aiScamFlagged) {
                        ScamWarningBanner(reason = listing.aiScamReason)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = listing.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${ListingFormatters.formatVndPerMonth(listing.pricePerMonthVnd)} • ${listing.district}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Đã xem ngày ${ListingFormatters.formatDate(entry.viewedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRemoveEntry(listing.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Xóa khỏi lịch sử")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { onReportItem(listing.id) }) {
                            Text("Báo cáo tin này")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportListingTabContent(
    state: ReportAndHistoryUiState,
    onSelectListingToReport: (String) -> Unit,
    onSelectReason: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPickEvidence: () -> Unit,
    onRemoveEvidence: (String) -> Unit,
    onSubmitReport: () -> Unit
) {
    var listingDropdownOpen by remember { mutableStateOf(false) }
    val selectedListing = state.availableListings.firstOrNull { it.id == state.selectedListingId }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "report_form") {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Gửi báo cáo vi phạm / lừa đảo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Box {
                        OutlinedButton(
                            onClick = { listingDropdownOpen = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = selectedListing?.title ?: "Chọn tin đăng cần báo cáo",
                                maxLines = 1
                            )
                        }
                        DropdownMenu(
                            expanded = listingDropdownOpen,
                            onDismissRequest = { listingDropdownOpen = false }
                        ) {
                            state.availableListings.forEach { listing ->
                                DropdownMenuItem(
                                    text = { Text("${listing.title} (${listing.district})") },
                                    onClick = {
                                        listingDropdownOpen = false
                                        onSelectListingToReport(listing.id)
                                    }
                                )
                            }
                        }
                    }

                    if (selectedListing?.aiScamFlagged == true) {
                        ScamWarningBanner(reason = selectedListing.aiScamReason)
                    }

                    Text("Lý do báo cáo", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ReportReasons.items.forEach { reason ->
                            FilterChip(
                                selected = state.selectedReason == reason,
                                onClick = { onSelectReason(reason) },
                                label = { Text(reason) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.description,
                        onValueChange = onDescriptionChange,
                        label = { Text("Mô tả chi tiết *") },
                        placeholder = { Text("VD: Yêu cầu chuyển cọc trước qua Zalo, ảnh lấy từ nguồn khác...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = onPickEvidence) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ảnh chứng cứ (${state.evidenceUris.size}/5)")
                        }
                    }

                    if (state.evidenceUris.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.evidenceUris, key = { it }) { uri ->
                                Box(modifier = Modifier.size(80.dp)) {
                                    HomieImage(
                                        model = uri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(32.dp)
                                            .clickable { onRemoveEvidence(uri) }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .background(
                                                    MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
                                                    CircleShape
                                                )
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Xóa",
                                                tint = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onSubmitReport,
                        enabled = !state.isSubmitting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (state.isSubmitting) "Đang gửi..." else "Gửi báo cáo")
                    }
                }
            }
        }

        item(key = "my_reports_header") {
            Text(
                text = "Trạng thái báo cáo đã gửi (${state.myReports.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (state.myReports.isEmpty()) {
            item(key = "no_reports") {
                Text(
                    text = "Bạn chưa gửi báo cáo nào.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.myReports, key = { it.id }) { report ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = report.reason,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = ListingFormatters.formatReportStatusLabel(report.status),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Text(report.description, style = MaterialTheme.typography.bodySmall)
                        if (report.adminActionLog.isNotBlank()) {
                            Text(
                                text = "Phản hồi: ${report.adminActionLog}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(
                            text = "Gửi ngày ${ListingFormatters.formatDate(report.createdAt)} • ${report.evidenceUrls.size} ảnh đính kèm",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "ReportAndHistory Light", showBackground = true)
@Preview(
    name = "ReportAndHistory Dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ReportAndHistoryPreview() {
    HomieTheme {
        Surface {
            ReportAndHistoryContent(
                state = ReportAndHistoryUiState(
                    isLoading = false,
                    historyItems = FakeListingsSeed.listings.take(2).map { ViewHistoryItem(it, it.updatedAt) },
                    availableListings = FakeListingsSeed.listings,
                    myReports = FakeListingsSeed.reports
                ),
                onBack = {},
                onSelectTab = {},
                onRemoveHistoryEntry = {},
                onClearHistory = {},
                onSelectListingToReport = {},
                onSelectReason = {},
                onDescriptionChange = {},
                onPickEvidence = {},
                onRemoveEvidence = {},
                onSubmitReport = {},
                onRetry = {},
                onMessageShown = {}
            )
        }
    }
}
