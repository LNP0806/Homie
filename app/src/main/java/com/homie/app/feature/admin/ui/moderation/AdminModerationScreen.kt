package com.homie.app.feature.admin.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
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
import com.homie.app.core.model.Report
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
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

@Composable
internal fun AdminModerationContent(
    state: AdminModerationUiState,
    onBack: () -> Unit,
    onSelectTab: (ModerationTab) -> Unit,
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
    AdminScaffold(
        title = "Duyệt KYC & Báo cáo",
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
                    PrimaryTabRow(selectedTabIndex = state.selectedTab.ordinal) {
                        Tab(
                            selected = state.selectedTab == ModerationTab.KYC,
                            onClick = { onSelectTab(ModerationTab.KYC) },
                            text = { Text("KYC (${state.pendingKycCount})") }
                        )
                        Tab(
                            selected = state.selectedTab == ModerationTab.REPORTS,
                            onClick = { onSelectTab(ModerationTab.REPORTS) },
                            text = { Text("Báo cáo (${state.openReportCount})") }
                        )
                    }

                    when (state.selectedTab) {
                        ModerationTab.KYC -> {
                            if (state.verifications.isEmpty()) {
                                EmptyState("Không có yêu cầu KYC nào.")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(state.verifications, key = { it.id }) { req ->
                                        KycCard(
                                            request = req,
                                            onApprove = { onApproveKyc(req.id) },
                                            onReject = { onOpenRejectDialog(req) }
                                        )
                                    }
                                }
                            }
                        }

                        ModerationTab.REPORTS -> {
                            if (state.reports.isEmpty()) {
                                EmptyState("Không có báo cáo vi phạm nào.")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(state.reports, key = { it.id }) { report ->
                                        ReportCard(
                                            report = report,
                                            onResolve = { onOpenResolveDialog(report) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                state.rejectingVerification?.let { req ->
                    var reason by remember(req.id) { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = onDismissRejectDialog,
                        title = { Text("Từ chối KYC – ${req.extractedFullName}") },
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
                            Button(onClick = { onConfirmReject(req.id, reason) }) { Text("Xác nhận từ chối") }
                        },
                        dismissButton = { TextButton(onClick = onDismissRejectDialog) { Text("Huỷ") } }
                    )
                }

                state.resolvingReport?.let { report ->
                    var selectedAction by remember(report.id) {
                        mutableStateOf(
                            if (report.targetType == "listing") ModerationAction.HIDE_LISTING else ModerationAction.WARN_USER
                        )
                    }
                    var note by remember(report.id) { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = onDismissResolveDialog,
                        title = { Text("Xử lý báo cáo #${report.id}") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Chọn biện pháp xử lý:", style = MaterialTheme.typography.labelMedium)
                                ModerationAction.entries.forEach { action ->
                                    FilterChip(
                                        selected = selectedAction == action,
                                        onClick = { selectedAction = action },
                                        label = { Text(action.label) }
                                    )
                                }
                                OutlinedTextField(
                                    value = note,
                                    onValueChange = { note = it },
                                    label = { Text("Ghi chú nhật ký xử lý") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = { onConfirmResolve(report.id, selectedAction, note) }) {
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
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val isPending = request.status == VerificationStatus.PENDING
    val (bg, fg) = when (request.status) {
        VerificationStatus.VERIFIED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        VerificationStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = request.extractedFullName.ifBlank { request.userId },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                AdminPill(verificationStatusLabel(request.status), bg, fg)
            }
            Text("Số CCCD (OCR): ${request.idCardNumber}", style = MaterialTheme.typography.bodySmall)
            Text("Email SV: ${request.studentEmail}", style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Ảnh đính kèm: CCCD mặt trước, mặt sau & Selfie đối chiếu",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (request.rejectionReason.isNotBlank()) {
                Text(
                    text = "Lý do từ chối: ${request.rejectionReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (isPending) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onApprove, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Duyệt")
                    }
                    OutlinedButton(onClick = onReject, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Từ chối")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportCard(
    report: Report,
    onResolve: () -> Unit
) {
    val isOpen = report.status == "open" || report.status == "reviewing"
    val typeLabel = if (report.targetType == "listing") "Tin đăng" else "Người dùng"
    val statusLabel = when (report.status) {
        "resolved" -> "Đã xử lý"
        "dismissed" -> "Đã bỏ qua"
        else -> "Chờ xử lý"
    }
    val (bg, fg) = if (isOpen) {
        MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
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
                AdminPill(statusLabel, bg, fg)
            }
            Text(report.description, style = MaterialTheme.typography.bodySmall)
            Text(
                text = "Đối tượng: ${report.targetId} • Người báo cáo: ${report.reporterId}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (report.adminActionLog.isNotBlank()) {
                Text(
                    text = "Nhật ký: ${report.adminActionLog}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (isOpen) {
                Button(onClick = onResolve, modifier = Modifier.fillMaxWidth()) {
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
