package com.homie.app.feature.coliving.ui

import android.content.Intent
import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Household
import com.homie.app.core.model.RoommateAgreement
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.EmptyStateAction
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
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
                runCatching {
                    val shareIntent = AgreementPdfExporter.exportAndCreateShareIntent(
                        context = context,
                        household = household,
                        agreement = agreement,
                        members = state.members
                    )
                    context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ thoả thuận PDF"))
                }.onFailure {
                    viewModel.notifyMessage("Không xuất được PDF: ${it.message}")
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
    ColivingScaffold(
        title = "Thoả thuận ở ghép",
        onBack = onBack,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            if (selected != null) {
                IconButton(onClick = onExportPdf) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "Xuất PDF")
                }
            }
            if (state.household != null) {
                IconButton(onClick = { onOpenDialog(AgreementDialog.PICK_TEMPLATE) }) {
                    Icon(Icons.Default.Add, contentDescription = "Tạo từ mẫu")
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Version selector
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.agreements, key = { it.id }) { item ->
                                FilterChip(
                                    selected = item.id == selected.id,
                                    onClick = { onSelectAgreement(item.id) },
                                    label = {
                                        Text("v${item.version} • ${agreementStatusLabel(item.status)}")
                                    }
                                )
                            }
                        }
                    }

                    // Status & actions header
                    item {
                        val (bg, fg) = when (selected.status) {
                            AgreementStatus.ACTIVE ->
                                MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                            AgreementStatus.PENDING_SIGNATURES ->
                                MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            else ->
                                MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Phiên bản v${selected.version}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(
                                        text = agreementStatusLabel(selected.status),
                                        containerColor = bg,
                                        contentColor = fg
                                    )
                                }
                                Text(
                                    text = "Tiến độ ký: ${selected.signaturesByUser.size}/${state.members.size} thành viên",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onOpenDialog(AgreementDialog.SIGN) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (hasUserSigned) "Ký lại" else "Ký điện tử")
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenDialog(AgreementDialog.EDIT_TERMS) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sửa điều khoản")
                                    }
                                }
                            }
                        }
                    }

                    // Terms detail card
                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Chi tiết điều khoản",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TermRow("Tiền phòng / tháng", formatVnd(selected.monthlyRentVnd))
                                TermRow("Tiền đặt cọc", formatVnd(selected.depositVnd))
                                HorizontalDivider()
                                TermRow("Chia điện nước", selected.utilitySplitRule)
                                TermRow("Giờ yên tĩnh", selected.quietHours)
                                TermRow("Khách qua đêm", selected.overnightGuestPolicy)
                                TermRow("Thú cưng", selected.petPolicy)
                            }
                        }
                    }

                    // Signatures card
                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Chữ ký thành viên",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                state.members.forEach { member ->
                                    val sig = selected.signaturesByUser[member.uid]
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        MemberAvatar(member.displayName, size = 34)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(member.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = if (sig != null) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = if (sig != null) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = if (sig != null) "Đã ký xác nhận" else "Đang chờ ký",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (sig != null) {
                                            SignaturePreviewBox(
                                                signatureData = sig,
                                                modifier = Modifier.width(108.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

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
}

@Composable
private fun TermRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun AgreementDialogs(
    dialog: AgreementDialog?,
    agreement: RoommateAgreement,
    templates: List<AgreementTemplate>,
    onDismiss: () -> Unit,
    onCreateFromTemplate: (AgreementTemplate, Long, Long) -> Unit,
    onUpdateTerms: (Long, Long, String, String, String, String) -> Unit,
    onSign: (String) -> Unit
) {
    when (dialog) {
        AgreementDialog.PICK_TEMPLATE -> {
            var rent by remember { mutableStateOf(agreement.monthlyRentVnd.toString()) }
            var deposit by remember { mutableStateOf(agreement.depositVnd.toString()) }
            var chosen by remember(templates) { mutableStateOf(templates.firstOrNull()) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Tạo thoả thuận từ mẫu") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        templates.forEach { tpl ->
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { chosen = tpl }
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(
                                        text = if (chosen?.id == tpl.id) "✓ ${tpl.name}" else tpl.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (chosen?.id == tpl.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = rent,
                            onValueChange = { rent = it.filter(Char::isDigit) },
                            label = { Text("Tiền phòng (VNĐ)") }
                        )
                        OutlinedTextField(
                            value = deposit,
                            onValueChange = { deposit = it.filter(Char::isDigit) },
                            label = { Text("Tiền cọc (VNĐ)") }
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = chosen != null,
                        onClick = {
                            chosen?.let {
                                onCreateFromTemplate(it, rent.toLongOrNull() ?: 0L, deposit.toLongOrNull() ?: 0L)
                            }
                        }
                    ) { Text("Tạo mới") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        AgreementDialog.EDIT_TERMS -> {
            var rent by remember(agreement) { mutableStateOf(agreement.monthlyRentVnd.toString()) }
            var deposit by remember(agreement) { mutableStateOf(agreement.depositVnd.toString()) }
            var utility by remember(agreement) { mutableStateOf(agreement.utilitySplitRule) }
            var quiet by remember(agreement) { mutableStateOf(agreement.quietHours) }
            var guest by remember(agreement) { mutableStateOf(agreement.overnightGuestPolicy) }
            var pet by remember(agreement) { mutableStateOf(agreement.petPolicy) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Sửa điều khoản") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (agreement.status == AgreementStatus.ACTIVE) {
                            Text(
                                text = "Lưu ý: Bản này đang hiệu lực. Khi lưu sẽ tạo phiên bản v${agreement.version + 1} và yêu cầu tất cả thành viên ký lại.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        OutlinedTextField(value = rent, onValueChange = { rent = it.filter(Char::isDigit) }, label = { Text("Tiền phòng (VNĐ)") })
                        OutlinedTextField(value = deposit, onValueChange = { deposit = it.filter(Char::isDigit) }, label = { Text("Tiền cọc (VNĐ)") })
                        OutlinedTextField(value = utility, onValueChange = { utility = it }, label = { Text("Chia điện nước") })
                        OutlinedTextField(value = quiet, onValueChange = { quiet = it }, label = { Text("Giờ yên tĩnh") })
                        OutlinedTextField(value = guest, onValueChange = { guest = it }, label = { Text("Khách qua đêm") })
                        OutlinedTextField(value = pet, onValueChange = { pet = it }, label = { Text("Thú cưng") })
                    }
                },
                confirmButton = {
                    Button(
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
                    ) { Text("Lưu điều khoản") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        AgreementDialog.SIGN -> {
            var signatureData by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ký thoả thuận v${agreement.version}") },
                text = {
                    SignaturePad(onSignatureChanged = { signatureData = it })
                },
                confirmButton = {
                    Button(
                        enabled = signatureData.isNotBlank(),
                        onClick = { onSign(signatureData) }
                    ) { Text("Xác nhận ký") }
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
