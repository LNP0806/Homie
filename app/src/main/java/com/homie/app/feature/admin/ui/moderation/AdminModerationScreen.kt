package com.homie.app.feature.admin.ui

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieDestructiveButton
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.admin.data.ModerationAction

private data class InspectedKycDoc(
    val request: VerificationRequest,
    val title: String,
    val imageUrl: String
)

private fun isRenderableImageUrl(url: String): Boolean =
    url.startsWith("http://") ||
        url.startsWith("https://") ||
        url.startsWith("content://") ||
        url.startsWith("file://") ||
        url.startsWith("data:image/")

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
    var inspectingKyc by remember { mutableStateOf<InspectedKycDoc?>(null) }
    val tokens = HomieTheme.tokens
    val dialogShape = RoundedCornerShape(tokens.sheetCornerRadius)

    HomieScaffold(
        title = "Kiểm duyệt",
        subtitle = "${state.pendingKycCount} KYC chờ • ${state.openReportCount} báo cáo mở",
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
                    HomieSegmentedControl(
                        options = listOf(
                            "Duyệt KYC (${state.pendingKycCount})",
                            "Báo cáo (${state.openReportCount})"
                        ),
                        selectedIndex = state.selectedTab.ordinal,
                        onSelect = { idx -> onSelectTab(ModerationTab.entries[idx]) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    when (state.selectedTab) {
                        ModerationTab.KYC -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    HomieFilterChip(
                                        label = "Tất cả (${state.verifications.size})",
                                        selected = !state.onlyPendingKyc,
                                        onClick = { onSetOnlyPendingKyc(false) }
                                    )
                                }
                                item {
                                    HomieFilterChip(
                                        label = "Chờ duyệt (${state.pendingKycCount})",
                                        selected = state.onlyPendingKyc,
                                        onClick = { onSetOnlyPendingKyc(true) }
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
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(visibleKyc, key = { it.id }) { req ->
                                        KycCard(
                                            request = req,
                                            isSubmitting = state.isSubmitting,
                                            onInspectDoc = { docTitle, imageUrl ->
                                                inspectingKyc = InspectedKycDoc(req, docTitle, imageUrl)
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
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    HomieFilterChip(
                                        label = "Tất cả (${state.reports.size})",
                                        selected = !state.onlyOpenReports,
                                        onClick = { onSetOnlyOpenReports(false) }
                                    )
                                }
                                item {
                                    HomieFilterChip(
                                        label = "Chờ xử lý (${state.openReportCount})",
                                        selected = state.onlyOpenReports,
                                        onClick = { onSetOnlyOpenReports(true) }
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
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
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

                inspectingKyc?.let { doc ->
                    val req = doc.request
                    val hasRenderableImage = isRenderableImageUrl(doc.imageUrl)
                    AlertDialog(
                        onDismissRequest = { inspectingKyc = null },
                        shape = dialogShape,
                        containerColor = tokens.glassSurfaceElevated,
                        title = { Text(doc.title, style = MaterialTheme.typography.titleLarge) },
                        text = {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, tokens.glassBorder)
                                ) {
                                    if (hasRenderableImage) {
                                        HomieImage(
                                            model = doc.imageUrl,
                                            contentDescription = doc.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(210.dp)
                                        )
                                    } else {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (doc.title.contains("Selfie")) Icons.Rounded.Face else Icons.Rounded.Badge,
                                                contentDescription = null,
                                                modifier = Modifier.size(44.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Bản đối chiếu: ${doc.title}",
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
                        shape = dialogShape,
                        containerColor = tokens.glassSurfaceElevated,
                        title = {
                            Text(
                                "Từ chối KYC: ${req.extractedFullName.ifBlank { req.userId }}",
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        text = {
                            HomieGlassTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                label = "Lý do từ chối (bắt buộc)",
                                singleLine = false,
                                minLines = 2
                            )
                        },
                        confirmButton = {
                            HomieDestructiveButton(
                                text = "Xác nhận từ chối",
                                enabled = reason.isNotBlank() && !state.isSubmitting,
                                onClick = { onConfirmReject(req.id, reason) }
                            )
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
                        shape = dialogShape,
                        containerColor = tokens.glassSurfaceElevated,
                        title = { Text("Xử lý báo cáo #${report.id}", style = MaterialTheme.typography.titleLarge) },
                        text = {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Chọn biện pháp xử lý:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    availableActions.forEach { action ->
                                        HomieFilterChip(
                                            label = action.label,
                                            selected = selectedAction == action,
                                            onClick = { selectedAction = action }
                                        )
                                    }
                                }
                                HomieGlassTextField(
                                    value = note,
                                    onValueChange = { note = it },
                                    label = "Ghi chú nhật ký xử lý",
                                    singleLine = false,
                                    minLines = 2
                                )
                            }
                        },
                        confirmButton = {
                            HomieGradientButton(
                                text = "Áp dụng",
                                enabled = !state.isSubmitting,
                                onClick = { onConfirmResolve(report.id, selectedAction, note) }
                            )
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
    val tokens = HomieTheme.tokens
    val (bg, fg) = when (request.status) {
        VerificationStatus.VERIFIED -> tokens.successContainer to tokens.onSuccessContainer
        VerificationStatus.REJECTED -> scheme.errorContainer to scheme.onErrorContainer
        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
    val displayName = request.extractedFullName.ifBlank { request.userId }

    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = isPending,
        borderColor = if (isPending) scheme.primary.copy(alpha = 0.35f) else tokens.glassBorder
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomieAvatar(
                        name = displayName,
                        photoUrl = request.selfieImageUrl.ifBlank { null },
                        size = 42.dp,
                        isVerified = request.status == VerificationStatus.VERIFIED
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "CCCD: ${request.idCardNumber.ifBlank { "—" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                HomieStatusPill(
                    text = verificationStatusLabel(request.status),
                    containerColor = bg,
                    contentColor = fg
                )
            }

            if (request.studentEmail.isNotBlank()) {
                Text(
                    text = "Email SV: ${request.studentEmail}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }

            // Document preview tiles with HomieImage for CCCD front/back & Selfie
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KycDocPreviewTile(
                    label = "CCCD trước",
                    imageUrl = request.frontIdImageUrl,
                    fallbackIcon = Icons.Rounded.Image,
                    onClick = { onInspectDoc("CCCD mặt trước", request.frontIdImageUrl) },
                    modifier = Modifier.weight(1f)
                )
                KycDocPreviewTile(
                    label = "CCCD sau",
                    imageUrl = request.backIdImageUrl,
                    fallbackIcon = Icons.Rounded.Badge,
                    onClick = { onInspectDoc("CCCD mặt sau", request.backIdImageUrl) },
                    modifier = Modifier.weight(1f)
                )
                KycDocPreviewTile(
                    label = "Selfie",
                    imageUrl = request.selfieImageUrl,
                    fallbackIcon = Icons.Rounded.Face,
                    onClick = { onInspectDoc("Ảnh Selfie đối chiếu", request.selfieImageUrl) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (request.rejectionReason.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.errorContainer
                ) {
                    Text(
                        text = "Lý do từ chối: ${request.rejectionReason}",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onErrorContainer
                    )
                }
            }

            if (isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomieGradientButton(
                        text = "Duyệt",
                        onClick = onApprove,
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1f),
                        leadingIcon = {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    )
                    HomieDestructiveButton(
                        text = "Từ chối",
                        onClick = onReject,
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Từ chối", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun KycDocPreviewTile(
    label: String,
    imageUrl: String,
    fallbackIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = HomieTheme.tokens
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, tokens.glassBorder)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (isRenderableImageUrl(imageUrl)) {
                HomieImage(
                    model = imageUrl,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = "Xem $label",
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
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
    val tokens = HomieTheme.tokens
    val (bg, fg) = if (isOpen) {
        scheme.errorContainer to scheme.onErrorContainer
    } else {
        tokens.successContainer to tokens.onSuccessContainer
    }

    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = isOpen,
        borderColor = if (isOpen) scheme.error.copy(alpha = 0.4f) else tokens.glassBorder
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isOpen) scheme.errorContainer else scheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.ReportProblem,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (isOpen) scheme.error else scheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "$typeLabel • ${report.reason}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                HomieStatusPill(text = statusLabel, containerColor = bg, contentColor = fg)
            }

            Text(
                text = report.description,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface
            )

            Text(
                text = "Đối tượng: ${report.targetId} • Báo cáo bởi: ${report.reporterId}",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )

            if (report.evidenceUrls.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(report.evidenceUrls) { url ->
                        HomieImage(
                            model = url,
                            contentDescription = "Bằng chứng báo cáo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }

            if (report.adminActionLog.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.primaryContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "Nhật ký xử lý: ${report.adminActionLog}",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onPrimaryContainer
                    )
                }
            }

            if (isOpen) {
                HomieGradientButton(
                    text = "Xử lý vi phạm",
                    onClick = onResolve,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
            }
        }
    }
}

@Preview(name = "Moderation Light", showBackground = true)
@Preview(name = "Moderation Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AdminModerationPreview() {
    HomieTheme {
        HomieAuroraBackground {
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
}
