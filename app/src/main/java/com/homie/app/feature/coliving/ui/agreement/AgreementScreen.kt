package com.homie.app.feature.coliving.ui

import android.content.Intent
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Household
import com.homie.app.core.model.RoommateAgreement
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.EmptyStateAction
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.coliving.data.AgreementStatus
import com.homie.app.feature.coliving.data.AgreementTemplate

@Composable
fun AgreementScreen(
    onBack: () -> Unit,
    viewModel: AgreementViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    AgreementContent(
        state = state,
        onBack = onBack,
        onSelectAgreement = viewModel::selectAgreement,
        onOpenDialog = viewModel::openDialog,
        onDismissDialog = viewModel::dismissDialog,
        onCreateFromTemplate = viewModel::createFromTemplate,
        onUpdateTerms = viewModel::updateTerms,
        onSign = viewModel::signCurrentAgreement,
        onExportPdf = {
            val household = state.household
            val agreement = state.selectedAgreement
            if (household != null && agreement != null) {
                scope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            AgreementPdfExporter.exportAndCreateShareIntent(
                                context = context,
                                household = household,
                                agreement = agreement,
                                members = state.members
                            )
                        }
                    }
                    result.onSuccess { shareIntent ->
                        context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ thoả thuận PDF"))
                    }.onFailure {
                        viewModel.notifyMessage("Không xuất được PDF: ${it.message}")
                    }
                }
            }
        },
        onMessageShown = viewModel::onMessageShown,
        onRetry = viewModel::retry
    )
}

@Composable
internal fun AgreementContent(
    state: AgreementUiState,
    onBack: () -> Unit,
    onSelectAgreement: (String) -> Unit,
    onOpenDialog: (AgreementDialog) -> Unit,
    onDismissDialog: () -> Unit,
    onCreateFromTemplate: (AgreementTemplate, Long, Long) -> Unit,
    onUpdateTerms: (Long, Long, String, String, String, String) -> Unit,
    onSign: (String) -> Unit,
    onExportPdf: () -> Unit,
    onMessageShown: () -> Unit,
    onRetry: () -> Unit
) {
    val selected = state.selectedAgreement
    val tokens = HomieTheme.tokens

    HomieScaffold(
        title = "Thoả thuận ở ghép",
        subtitle = state.household?.name,
        onBack = onBack,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            if (selected != null) {
                HomieIconGlassButton(
                    onClick = onExportPdf,
                    contentDescription = "Xuất PDF",
                    size = 40.dp,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Icon(
                        Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            if (state.household != null) {
                HomieIconGlassButton(
                    onClick = { onOpenDialog(AgreementDialog.PICK_TEMPLATE) },
                    contentDescription = "Tạo từ mẫu",
                    size = 40.dp,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.errorMessage != null -> ErrorState(
                message = state.errorMessage,
                onRetry = onRetry,
                modifier = Modifier.padding(padding)
            )
            state.household == null -> EmptyState(
                message = NO_HOUSEHOLD_MESSAGE,
                modifier = Modifier.padding(padding)
            )
            selected == null -> EmptyState(
                message = "Phòng chưa có thoả thuận ở ghép nào.",
                action = EmptyStateAction("Tạo từ mẫu") { onOpenDialog(AgreementDialog.PICK_TEMPLATE) },
                modifier = Modifier.padding(padding)
            )
            else -> {
                val hasUserSigned = state.currentUserId in selected.signaturesByUser
                val memberIds = state.members.map { it.uid }.toSet()
                val signedMemberCount = selected.signaturesByUser.keys.count { it in memberIds }
                val totalMembers = state.members.size.coerceAtLeast(1)
                val signProgress = (signedMemberCount.toFloat() / totalMembers.toFloat()).coerceIn(0f, 1f)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.agreements, key = { it.id }) { item ->
                                HomieFilterChip(
                                    label = "v${item.version} • ${agreementStatusLabel(item.status)}",
                                    selected = item.id == selected.id,
                                    onClick = { onSelectAgreement(item.id) }
                                )
                            }
                        }
                    }

                    // Status & actions hero card
                    item {
                        val (bg, fg) = when (selected.status) {
                            AgreementStatus.ACTIVE -> tokens.successContainer to tokens.onSuccessContainer
                            AgreementStatus.PENDING_SIGNATURES ->
                                MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            else ->
                                MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        HomieGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Phiên bản v${selected.version}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    HomieStatusPill(
                                        text = agreementStatusLabel(selected.status),
                                        containerColor = bg,
                                        contentColor = fg
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Tiến độ ký xác nhận",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "$signedMemberCount/${state.members.size} thành viên",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                OceanGradientProgressBar(progress = signProgress, height = 8.dp)

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val isFullySigned = selected.status == AgreementStatus.ACTIVE
                                    HomieGradientButton(
                                        text = when {
                                            isFullySigned -> "Đã ký đủ"
                                            hasUserSigned -> "Ký lại"
                                            else -> "Ký điện tử"
                                        },
                                        onClick = { onOpenDialog(AgreementDialog.SIGN) },
                                        enabled = !isFullySigned,
                                        modifier = Modifier.weight(1f),
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Draw,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    )
                                    HomieGlassButton(
                                        text = "Chỉnh sửa",
                                        onClick = { onOpenDialog(AgreementDialog.EDIT_TERMS) },
                                        modifier = Modifier.weight(1f),
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    )
                                }

                                HomieGradientButton(
                                    text = "Xuất PDF thoả thuận",
                                    onClick = onExportPdf,
                                    modifier = Modifier.fillMaxWidth(),
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.PictureAsPdf,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Clauses card
                    item {
                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Chi tiết điều khoản",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MoneyHighlightBox(
                                        label = "Tiền phòng / tháng",
                                        value = formatVnd(selected.monthlyRentVnd),
                                        modifier = Modifier.weight(1f)
                                    )
                                    MoneyHighlightBox(
                                        label = "Tiền đặt cọc",
                                        value = formatVnd(selected.depositVnd),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                ClauseRow(Icons.Rounded.ElectricBolt, "Chia điện nước", selected.utilitySplitRule)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                ClauseRow(Icons.Rounded.Bedtime, "Giờ yên tĩnh", selected.quietHours)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                ClauseRow(Icons.Rounded.Groups, "Khách qua đêm", selected.overnightGuestPolicy)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                ClauseRow(Icons.Rounded.Pets, "Thú cưng", selected.petPolicy)
                            }
                        }
                    }

                    // Member Signatures card
                    item {
                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Chữ ký thành viên",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                state.members.forEachIndexed { idx, member ->
                                    val sig = selected.signaturesByUser[member.uid]
                                    val signed = !sig.isNullOrBlank()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        HomieAvatar(
                                            name = member.displayName,
                                            photoUrl = member.avatarUrl,
                                            size = 40.dp,
                                            showGradientRing = signed,
                                            isVerified = member.verificationStatus == VerificationStatus.VERIFIED
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = member.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            HomieStatusPill(
                                                text = if (signed) "Đã ký" else "Chờ ký",
                                                containerColor = if (signed) {
                                                    tokens.successContainer
                                                } else {
                                                    MaterialTheme.colorScheme.tertiaryContainer
                                                },
                                                contentColor = if (signed) {
                                                    tokens.onSuccessContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onTertiaryContainer
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = if (signed) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(13.dp),
                                                        tint = if (signed) {
                                                            tokens.onSuccessContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onTertiaryContainer
                                                        }
                                                    )
                                                }
                                            )
                                        }
                                        if (!sig.isNullOrBlank()) {
                                            SignaturePreviewBox(
                                                signatureData = sig,
                                                modifier = Modifier.width(104.dp)
                                            )
                                        }
                                    }
                                    if (idx < state.members.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.household != null) {
            AgreementDialogs(
                dialog = state.activeDialog,
                agreement = selected,
                templates = state.templates,
                onDismiss = onDismissDialog,
                onCreateFromTemplate = onCreateFromTemplate,
                onUpdateTerms = onUpdateTerms,
                onSign = onSign
            )
        }
    }
}

@Composable
private fun MoneyHighlightBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ClauseRow(icon: ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AgreementDialogs(
    dialog: AgreementDialog?,
    agreement: RoommateAgreement?,
    templates: List<AgreementTemplate>,
    onDismiss: () -> Unit,
    onCreateFromTemplate: (AgreementTemplate, Long, Long) -> Unit,
    onUpdateTerms: (Long, Long, String, String, String, String) -> Unit,
    onSign: (String) -> Unit
) {
    val tokens = HomieTheme.tokens
    val dialogShape = RoundedCornerShape(tokens.sheetCornerRadius)

    when (dialog) {
        AgreementDialog.PICK_TEMPLATE -> {
            var rent by remember(agreement) {
                mutableStateOf((agreement?.monthlyRentVnd ?: 0L).takeIf { it > 0L }?.toString().orEmpty())
            }
            var deposit by remember(agreement) {
                mutableStateOf((agreement?.depositVnd ?: 0L).takeIf { it > 0L }?.toString().orEmpty())
            }
            var chosen by remember(templates) { mutableStateOf(templates.firstOrNull()) }
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Tạo thoả thuận từ mẫu", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        templates.forEach { tpl ->
                            val isChosen = chosen?.id == tpl.id
                            HomieGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { chosen = tpl },
                                shape = RoundedCornerShape(16.dp),
                                elevated = isChosen,
                                borderColor = if (isChosen) MaterialTheme.colorScheme.primary else tokens.glassBorder,
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Text(
                                    text = if (isChosen) "✓ ${tpl.name}" else tpl.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = tpl.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HomieGlassTextField(
                            value = rent,
                            onValueChange = { rent = it.filter(Char::isDigit) },
                            label = "Tiền phòng (VNĐ)",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        HomieGlassTextField(
                            value = deposit,
                            onValueChange = { deposit = it.filter(Char::isDigit) },
                            label = "Tiền cọc (VNĐ)",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Tạo mới",
                        enabled = chosen != null,
                        onClick = {
                            chosen?.let {
                                onCreateFromTemplate(it, rent.toLongOrNull() ?: 0L, deposit.toLongOrNull() ?: 0L)
                            }
                        }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        AgreementDialog.EDIT_TERMS -> {
            if (agreement == null) return
            var rent by remember(agreement) { mutableStateOf(agreement.monthlyRentVnd.toString()) }
            var deposit by remember(agreement) { mutableStateOf(agreement.depositVnd.toString()) }
            var utility by remember(agreement) { mutableStateOf(agreement.utilitySplitRule) }
            var quiet by remember(agreement) { mutableStateOf(agreement.quietHours) }
            var guest by remember(agreement) { mutableStateOf(agreement.overnightGuestPolicy) }
            var pet by remember(agreement) { mutableStateOf(agreement.petPolicy) }
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Chỉnh sửa điều khoản", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (agreement.signaturesByUser.isNotEmpty() || agreement.status == AgreementStatus.ACTIVE) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = "Thoả thuận đã có chữ ký xác nhận. Khi lưu sẽ tạo phiên bản v${agreement.version + 1} và yêu cầu thành viên ký lại.",
                                    modifier = Modifier.padding(10.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                        HomieGlassTextField(
                            value = rent,
                            onValueChange = { rent = it.filter(Char::isDigit) },
                            label = "Tiền phòng (VNĐ)",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        HomieGlassTextField(
                            value = deposit,
                            onValueChange = { deposit = it.filter(Char::isDigit) },
                            label = "Tiền cọc (VNĐ)",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        HomieGlassTextField(value = utility, onValueChange = { utility = it }, label = "Chia điện nước", singleLine = false)
                        HomieGlassTextField(value = quiet, onValueChange = { quiet = it }, label = "Giờ yên tĩnh", singleLine = false)
                        HomieGlassTextField(value = guest, onValueChange = { guest = it }, label = "Khách qua đêm", singleLine = false)
                        HomieGlassTextField(value = pet, onValueChange = { pet = it }, label = "Thú cưng", singleLine = false)
                    }
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Lưu điều khoản",
                        onClick = {
                            onUpdateTerms(
                                rent.toLongOrNull() ?: 0L,
                                deposit.toLongOrNull() ?: 0L,
                                utility,
                                quiet,
                                guest,
                                pet
                            )
                        }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        AgreementDialog.SIGN -> {
            if (agreement == null) return
            var signatureData by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Ký thoả thuận v${agreement.version}", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, tokens.glassBorder)
                    ) {
                        SignaturePad(
                            onSignatureChanged = { signatureData = it },
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Xác nhận ký",
                        enabled = signatureData.isNotBlank(),
                        onClick = { onSign(signatureData) }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        null -> Unit
    }
}

@Preview(name = "Agreement Light", showBackground = true)
@Preview(name = "Agreement Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AgreementPreview() {
    val members = FakeDataset.users.take(3)
    HomieTheme {
        HomieAuroraBackground {
            AgreementContent(
                state = AgreementUiState(
                    isLoading = false,
                    currentUserId = DEMO_USER_ID,
                    household = Household(id = "h1", name = "Phòng 402", memberIds = members.map { it.uid }),
                    members = members,
                    agreements = listOf(
                        RoommateAgreement(
                            id = "a1",
                            householdId = "h1",
                            version = 1,
                            monthlyRentVnd = 7_500_000L,
                            depositVnd = 7_500_000L,
                            signaturesByUser = mapOf("demo_linh" to "0.1,0.5;0.5,0.2;0.9,0.7"),
                            status = AgreementStatus.PENDING_SIGNATURES
                        )
                    )
                ),
                onBack = {},
                onSelectAgreement = {},
                onOpenDialog = {},
                onDismissDialog = {},
                onCreateFromTemplate = { _, _, _ -> },
                onUpdateTerms = { _, _, _, _, _, _ -> },
                onSign = {},
                onExportPdf = {},
                onMessageShown = {},
                onRetry = {}
            )
        }
    }
}
