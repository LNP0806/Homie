package com.homie.app.feature.admin.ui

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.Report
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.admin.data.ModerationAction

@Composable
fun AdminModerationScreen(
    onBack: () -> Unit,
    viewModel: AdminModerationViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AdminModerationContent(
        state = state,
        onBack = onBack,
        onSelectTab = viewModel::selectTab,
        onSetOnlyPendingKyc = viewModel::setOnlyPendingKyc,
        onSetOnlyOpenReports = viewModel::setOnlyOpenReports,
        onApproveKyc = viewModel::approveKyc,
        onOpenRejectDialog = viewModel::openRejectDialog,
        onDismissRejectDialog = viewModel::dismissRejectDialog,
        onConfirmReject = viewModel::rejectKyc,
        onOpenResolveDialog = viewModel::openResolveDialog,
        onDismissResolveDialog = viewModel::dismissResolveDialog,
        onConfirmResolve = viewModel::resolveReport,
        onMessageShown = viewModel::onMessageShown,
        onRetry = viewModel::retry
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminModerationContent(
    state: AdminModerationUiState,
    onBack: () -> Unit,
    onSelectTab: (ModerationTab) -> Unit,
    onSetOnlyPendingKyc: (Boolean) -> Unit,
    onSetOnlyOpenReports: (Boolean) -> Unit,
    onApproveKyc: (String) -> Unit,
    onOpenRejectDialog: (VerificationRequest) -> Unit,
    onDismissRejectDialog: () -> Unit,
    onConfirmReject: (String, String) -> Unit,
    onOpenResolveDialog: (Report) -> Unit,
    onDismissResolveDialog: () -> Unit,
    onConfirmResolve: (String, ModerationAction, String) -> Unit,
    onMessageShown: () -> Unit,
    onRetry: () -> Unit
) {
    var inspectingKyc by remember { mutableStateOf<Triple<VerificationRequest, String, String>?>(null) }

    AdminScaffold(
        title = "Kiểm duyệt",
        onBack = onBack,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.errorMessage != null -> ErrorState(
                message = state.errorMessage,
                onRetry = onRetry,
                modifier = Modifier.padding(padding)
            )
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    PrimaryTabRow(
                        selectedTabIndex = state.selectedTab.ordinal,
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        Tab(
                            selected = state.selectedTab == ModerationTab.KYC,
                            onClick = { onSelectTab(ModerationTab.KYC) },
                            text = { Text("KYC (${state.pendingKycCount})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                        Tab(
                            selected = state.selectedTab == ModerationTab.REPORTS,
                            onClick = { onSelectTab(ModerationTab.REPORTS) },
                            text = { Text("Báo cáo (${state.openReportCount})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }

                    when (state.selectedTab) {
                        ModerationTab.KYC -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    FilterChip(
                                        selected = !state.onlyPendingKyc,
                                        onClick = { onSetOnlyPendingKyc(false) },
                                        label = { Text("Tất cả (${state.verifications.size})") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = state.onlyPendingKyc,
                                        onClick = { onSetOnlyPendingKyc(true) },
                                        label = { Text("Chờ duyệt (${state.pendingKycCount})") }
                                    )
                                }
                            }
                            val visibleKyc = state.visibleVerifications
                            if (visibleKyc.isEmpty()) {
                                EmptyState(
                                    if (state.onlyPendingKyc) "Không có yêu cầu KYC chờ duyệt."
                                    else "Không có yêu cầu KYC nào."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(visibleKyc, key = { it.id }) { req ->
                                        KycCard(
                                            request = req,
                                            isSubmitting = state.isSubmitting,
                                            onInspectDoc = { docTitle, docUrl ->
                                                inspectingKyc = Triple(req, docTitle, docUrl)
                                            },
                                            onApprove = { onApproveKyc(req.id) },
                                            onReject = { onOpenRejectDialog(req) }
                                        )
                                    }
                                }
                            }
                        }

                        ModerationTab.REPORTS -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    FilterChip(
                                        selected = !state.onlyOpenReports,
                                        onClick = { onSetOnlyOpenReports(false) },
                                        label = { Text("Tất cả (${state.reports.size})") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = state.onlyOpenReports,
                                        onClick = { onSetOnlyOpenReports(true) },
                                        label = { Text("Chờ xử lý (${state.openReportCount})") }
                                    )
                                }
                            }
                            val visibleReports = state.visibleReports
                            if (visibleReports.isEmpty()) {
                                EmptyState(
                                    if (state.onlyOpenReports) "Không có báo cáo chờ xử lý."
                                    else "Không có báo cáo vi phạm nào."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(visibleReports, key = { it.id }) { report ->
                                        ReportCard(
                                            report = report,
                                            isSubmitting = state.isSubmitting,
                                            onResolve = { onOpenResolveDialog(report) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                inspectingKyc?.let { (req, docTitle, docUrl) ->
                    val hasRenderableImage = docUrl.startsWith("http://") ||
                        docUrl.startsWith("https://") ||
                        docUrl.startsWith("content://") ||
                        docUrl.startsWith("file://") ||
                        docUrl.startsWith("data:image/")
                    AlertDialog(
                        onDismissRequest = { inspectingKyc = null },
                        title = { Text(docTitle) },
                        text = {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (hasRenderableImage) {
                                    HomieImage(
                                        model = docUrl,
                                        contentDescription = docTitle,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(200.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (docTitle.contains("Selfie")) Icons.Default.Face else Icons.Default.Badge,
                                                contentDescription = null,
                                                modifier = Modifier.size(40.dp),
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                text = "Bản đối chiếu: $docTitle",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Chưa có ảnh tải lên hoặc đang xem dữ liệu mẫu.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Text("Họ tên (OCR): ${req.extractedFullName.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
                                Text("Số CCCD: ${req.idCardNumber.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
                                Text("Email SV: ${req.studentEmail.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { inspectingKyc = null }) { Text("Đóng") }
                        }
                    )
                }

                state.rejectingVerification?.let { req ->
                    var reason by remember(req.id) { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = onDismissRejectDialog,
                        title = { Text("Từ chối KYC: ${req.extractedFullName.ifBlank { req.userId }}") },
                        text = {
                            OutlinedTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                label = { Text("Lý do từ chối (bắt buộc)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = { onConfirmReject(req.id, reason) },
                                enabled = reason.isNotBlank() && !state.isSubmitting
                            ) { Text("Xác nhận từ chối") }
                        },
                        dismissButton = { TextButton(onClick = onDismissRejectDialog) { Text("Huỷ") } }
                    )
                }

                state.resolvingReport?.let { report ->
                    val availableActions = remember(report.targetType) {
                        when (report.targetType) {
                            "listing" -> listOf(
                                ModerationAction.HIDE_LISTING,
                                ModerationAction.WARN_USER,
                                ModerationAction.DISMISS
                            )
                            "user" -> listOf(
                                ModerationAction.WARN_USER,
                                ModerationAction.SUSPEND_USER,
                                ModerationAction.BAN_USER,
                                ModerationAction.DISMISS
                            )
                            else -> ModerationAction.entries.filterNot { it == ModerationAction.HIDE_LISTING }
                        }
                    }
                    var selectedAction by remember(report.id) {
                        mutableStateOf(availableActions.first())
                    }
                    var note by remember(report.id) { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = onDismissResolveDialog,
                        title = { Text("Xử lý báo cáo #${report.id}") },
                        text = {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Chọn biện pháp xử lý:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    availableActions.forEach { action ->
                                        FilterChip(
                                            selected = selectedAction == action,
                                            onClick = { selectedAction = action },
                                            label = { Text(action.label) }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = note,
                                    onValueChange = { note = it },
                                    label = { Text("Ghi chú nhật ký xử lý") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = { onConfirmResolve(report.id, selectedAction, note) },
                                enabled = !state.isSubmitting
                            ) {
                                Text("Áp dụng")
                            }
                        },
                        dismissButton = { TextButton(onClick = onDismissResolveDialog) { Text("Huỷ") } }
                    )
                }
            }
        }
    }
}

@Composable
private fun KycCard(
    request: VerificationRequest,
    isSubmitting: Boolean,
    onInspectDoc: (String, String) -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val isPending = request.status == VerificationStatus.PENDING
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when (request.status) {
        VerificationStatus.VERIFIED -> scheme.secondaryContainer to scheme.onSecondaryContainer
        VerificationStatus.REJECTED -> scheme.errorContainer to scheme.onErrorContainer
        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = AdminCardShape,
        colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Badge, contentDescription = null, tint = scheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = request.extractedFullName.ifBlank { request.userId },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                AdminPill(verificationStatusLabel(request.status), bg, fg)
            }
            Text("Số CCCD (OCR): ${request.idCardNumber}", style = MaterialTheme.typography.bodySmall)
            Text(
                text = "Email SV: ${request.studentEmail}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )

            // Interactive document preview tiles for inspection before approval
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KycDocTile(
                    label = "CCCD trước",
                    icon = Icons.Default.Image,
                    onClick = { onInspectDoc("CCCD mặt trước", request.frontIdImageUrl) },
                    modifier = Modifier.weight(1f)
                )
                KycDocTile(
                    label = "CCCD sau",
                    icon = Icons.Default.Image,
                    onClick = { onInspectDoc("CCCD mặt sau", request.backIdImageUrl) },
                    modifier = Modifier.weight(1f)
                )
                KycDocTile(
                    label = "Selfie",
                    icon = Icons.Default.Face,
                    onClick = { onInspectDoc("Ảnh Selfie đối chiếu", request.selfieImageUrl) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (request.rejectionReason.isNotBlank()) {
                Text(
                    text = "Lý do từ chối: ${request.rejectionReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error
                )
            }
            if (isPending) {
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onApprove, enabled = !isSubmitting, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Duyệt", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(onClick = onReject, enabled = !isSubmitting, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Từ chối", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun KycDocTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Xem $label",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReportCard(
    report: Report,
    isSubmitting: Boolean,
    onResolve: () -> Unit
) {
    val isOpen = report.status == "open" || report.status == "reviewing"
    val typeLabel = if (report.targetType == "listing") "Tin đăng" else "Người dùng"
    val statusLabel = when (report.status) {
        "resolved" -> "Đã xử lý"
        "dismissed" -> "Đã bỏ qua"
        else -> "Chờ xử lý"
    }
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = if (isOpen) {
        scheme.errorContainer to scheme.onErrorContainer
    } else {
        scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = AdminCardShape,
        colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$typeLabel • ${report.reason}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                AdminPill(statusLabel, bg, fg)
            }
            Text(report.description, style = MaterialTheme.typography.bodySmall)
            Text(
                text = "Đối tượng: ${report.targetId} • Người báo cáo: ${report.reporterId}",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
            if (report.adminActionLog.isNotBlank()) {
                Text(
                    text = "Nhật ký: ${report.adminActionLog}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary
                )
            }
            if (isOpen) {
                Button(onClick = onResolve, enabled = !isSubmitting, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Xử lý vi phạm")
                }
            }
        }
    }
}

@Preview(name = "Moderation Light", showBackground = true)
@Preview(name = "Moderation Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AdminModerationPreview() {
    HomieTheme {
        AdminModerationContent(
            state = AdminModerationUiState(
                isLoading = false,
                verifications = listOf(
                    VerificationRequest(
                        id = "k1",
                        userId = "demo_minh",
                        studentEmail = "22120321@hcmut.edu.vn",
                        idCardNumber = "079202014589",
                        extractedFullName = "NGUYỄN QUANG MINH"
                    )
                ),
                reports = listOf(
                    Report(
                        id = "r1",
                        reporterId = "demo_linh",
                        targetType = "listing",
                        targetId = "lst_3",
                        reason = "Nghi ngờ lừa đảo",
                        description = "Giá rẻ bất thường."
                    )
                )
            ),
            onBack = {},
            onSelectTab = {},
            onSetOnlyPendingKyc = {},
            onSetOnlyOpenReports = {},
            onApproveKyc = {},
            onOpenRejectDialog = {},
            onDismissRejectDialog = {},
            onConfirmReject = { _, _ -> },
            onOpenResolveDialog = {},
            onDismissResolveDialog = {},
            onConfirmResolve = { _, _, _ -> },
            onMessageShown = {},
            onRetry = {}
        )
    }
}
