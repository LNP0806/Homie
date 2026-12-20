package com.homie.app.feature.listings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieScamWarningBanner
import com.homie.app.core.ui.designsystem.HomieSectionHeader
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.navigation.HomieRoutes

@Composable
fun ReportAndHistoryScreen(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val viewModel: ReportAndHistoryViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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

    HomieScaffold(
        title = "Báo cáo & Lịch sử xem",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            if (state.selectedTab == ReportHistoryTab.VIEW_HISTORY && state.historyItems.isNotEmpty()) {
                HomieIconGlassButton(
                    onClick = { confirmClear = true },
                    contentDescription = "Xóa tất cả lịch sử",
                    size = 40.dp,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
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
            HomieSegmentedControl(
                options = listOf(
                    "Đã xem (${state.historyItems.size})",
                    "Báo cáo (${state.myReports.size})"
                ),
                selectedIndex = tabIdx,
                onSelect = { index ->
                    onSelectTab(if (index == 0) ReportHistoryTab.VIEW_HISTORY else ReportHistoryTab.REPORT_LISTING)
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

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
        HomieConfirmDialog(
            title = "Xóa toàn bộ lịch sử xem?",
            message = "Danh sách các tin bạn đã xem gần đây sẽ bị xóa.",
            confirmLabel = "Xóa hết",
            dismissLabel = "Hủy",
            isDestructive = true,
            onConfirm = {
                onClearHistory()
                confirmClear = false
            },
            onDismiss = { confirmClear = false }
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
        modifier = Modifier.navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.listing.id }) { entry ->
            val listing = entry.listing
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOpenListing(listing.id) }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (listing.aiScamFlagged) {
                        HomieScamWarningBanner(reason = listing.aiScamReason)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = listing.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${ListingFormatters.formatVndPerMonth(listing.pricePerMonthVnd)} • ${listing.district}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Đã xem ngày ${ListingFormatters.formatDate(entry.viewedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HomieIconGlassButton(
                            onClick = { onRemoveEntry(listing.id) },
                            contentDescription = "Xóa khỏi lịch sử",
                            size = 36.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        HomieGlassPill(
                            onClick = { onReportItem(listing.id) },
                            elevated = true
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Flag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Báo cáo tin này",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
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
    val tokens = HomieTheme.tokens

    LazyColumn(
        modifier = Modifier.navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "report_form") {
            HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Gửi báo cáo vi phạm / lừa đảo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Box {
                        HomieGlassButton(
                            text = selectedListing?.title ?: "Chọn tin đăng cần báo cáo",
                            onClick = { listingDropdownOpen = true },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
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
                        HomieScamWarningBanner(reason = selectedListing.aiScamReason)
                    }

                    Text("Lý do báo cáo", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReportReasons.items.forEach { reason ->
                            HomieFilterChip(
                                label = reason,
                                selected = state.selectedReason == reason,
                                onClick = { onSelectReason(reason) }
                            )
                        }
                    }

                    HomieGlassTextField(
                        value = state.description,
                        onValueChange = onDescriptionChange,
                        label = "Mô tả chi tiết *",
                        placeholder = "VD: Yêu cầu chuyển cọc trước qua Zalo, ảnh lấy từ nguồn khác...",
                        singleLine = false,
                        minLines = 3
                    )

                    HomieGlassButton(
                        text = "Ảnh chứng cứ (${state.evidenceUris.size}/5)",
                        onClick = onPickEvidence,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )

                    if (state.evidenceUris.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.evidenceUris, key = { it }) { uri ->
                                Box(modifier = Modifier.size(78.dp)) {
                                    HomieImage(
                                        model = uri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    HomieIconGlassButton(
                                        onClick = { onRemoveEvidence(uri) },
                                        contentDescription = "Xóa",
                                        size = 28.dp,
                                        darkOverlay = true,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HomieGradientButton(
                        text = if (state.isSubmitting) "Đang gửi..." else "Gửi báo cáo",
                        onClick = onSubmitReport,
                        enabled = !state.isSubmitting,
                        loading = state.isSubmitting,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "my_reports_header") {
            HomieSectionHeader(
                title = "Báo cáo đã gửi (${state.myReports.size})",
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (state.myReports.isEmpty()) {
            item(key = "no_reports") {
                HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Bạn chưa gửi báo cáo nào.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.myReports, key = { it.id }) { report ->
                val (statusBg, statusFg) = when (report.status) {
                    "resolved" -> tokens.successContainer to tokens.onSuccessContainer
                    "reviewing" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                    "dismissed" -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                }
                HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = report.reason,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            HomieStatusPill(
                                text = ListingFormatters.formatReportStatusLabel(report.status),
                                containerColor = statusBg,
                                contentColor = statusFg
                            )
                        }
                        Text(
                            text = report.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (report.adminActionLog.isNotBlank()) {
                            Text(
                                text = "Phản hồi: ${report.adminActionLog}",
                                style = MaterialTheme.typography.labelMedium,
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
        HomieAuroraBackground {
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
