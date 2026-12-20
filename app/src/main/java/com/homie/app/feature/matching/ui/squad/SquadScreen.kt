package com.homie.app.feature.matching.ui

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Squad
import com.homie.app.core.model.User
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
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.data.SQUAD_MAX_MEMBERS
import com.homie.app.feature.matching.data.SquadDetail
import com.homie.app.navigation.HomieRoutes

@Composable
fun SquadScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val viewModel: SquadViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SquadContent(
        state = state,
        onBack = onBack,
        onOpenCreate = viewModel::openCreateDialog,
        onDismissCreate = viewModel::dismissCreateDialog,
        onToggleMember = viewModel::toggleMember,
        onCreate = viewModel::create,
        onPin = viewModel::pinListing,
        onVote = viewModel::vote,
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown,
        onOpenHousehold = { onNavigate(HomieRoutes.HOUSEHOLD_BOARD) }
    )
}

@Composable
fun SquadContent(
    state: SquadUiState,
    onBack: () -> Unit,
    onOpenCreate: () -> Unit,
    onDismissCreate: () -> Unit,
    onToggleMember: (String) -> Unit,
    onCreate: (String) -> Unit,
    onPin: (squadId: String, listingId: String) -> Unit,
    onVote: (squadId: String, listingId: String) -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit,
    onOpenHousehold: () -> Unit
) {
    val showContent = !state.isLoading && state.errorMessage == null && state.squads.isNotEmpty()
    HomieScaffold(
        title = "Nhóm ở ghép",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            HomieGlassPill(
                onClick = onOpenHousehold,
                elevated = true,
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Không gian phòng",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        floatingActionButton = {
            if (showContent) {
                HomieGradientButton(
                    text = "Tạo nhóm",
                    onClick = onOpenCreate,
                    shape = CircleShape,
                    modifier = Modifier.navigationBarsPadding(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            val error = state.errorMessage
            when {
                state.isLoading -> LoadingState()
                error != null -> ErrorState(error, onRetry)
                state.squads.isEmpty() -> EmptyState(
                    message = "Bạn chưa thuộc nhóm nào",
                    action = EmptyStateAction("Tạo nhóm", onOpenCreate),
                    icon = Icons.Rounded.Groups
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(state.squads, key = { it.squad.id }) { detail ->
                        SquadCard(detail, onPin, onVote)
                    }
                }
            }
        }
    }
    state.createDialog?.let { dialog ->
        CreateSquadDialog(state.partners, dialog, onToggleMember, onDismissCreate, onCreate)
    }
}

/** Who is in the group first, then what the group is deciding (pinned listings + votes); pinning is on demand. */
@Composable
private fun SquadCard(detail: SquadDetail, onPin: (String, String) -> Unit, onVote: (String, String) -> Unit) {
    var listingId by remember(detail.squad.id) { mutableStateOf("") }
    var pinOpen by remember(detail.squad.id) { mutableStateOf(false) }
    val tokens = HomieTheme.tokens

    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = detail.squad.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                HomieStatusPill(
                    text = "${detail.members.size}/$SQUAD_MAX_MEMBERS người",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                detail.members.forEach { member ->
                    MemberChip(
                        user = member,
                        isLeader = member.uid == detail.squad.leaderId
                    )
                }
            }
            HorizontalDivider(color = tokens.glassBorderOuter)
            Text("Tin đăng đã ghim", style = MaterialTheme.typography.titleSmall)
            if (detail.squad.pinnedListingIds.isEmpty()) {
                Text(
                    text = "Chưa ghim tin nào",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val totalMembers = detail.squad.memberIds.size.coerceAtLeast(detail.members.size).coerceAtLeast(1)
            detail.squad.pinnedListingIds.forEach { id ->
                val votes = detail.votesByListing[id] ?: 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = id,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            progress = { (votes.toFloat() / totalMembers).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = "$votes/$totalMembers phiếu",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (detail.myVote == id) {
                        HomieStatusPill(
                            text = "Bạn đã chọn",
                            containerColor = tokens.successContainer,
                            contentColor = tokens.onSuccessContainer
                        )
                    } else {
                        HomieGlassButton(
                            text = "Bình chọn",
                            onClick = { onVote(detail.squad.id, id) }
                        )
                    }
                }
            }
            if (pinOpen) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HomieGlassTextField(
                        value = listingId,
                        onValueChange = { listingId = it },
                        modifier = Modifier.weight(1f),
                        label = "Mã tin đăng"
                    )
                    HomieGradientButton(
                        text = "Ghim",
                        enabled = listingId.isNotBlank(),
                        onClick = {
                            onPin(detail.squad.id, listingId.trim())
                            listingId = ""
                            pinOpen = false
                        }
                    )
                    HomieIconGlassButton(
                        onClick = {
                            listingId = ""
                            pinOpen = false
                        },
                        contentDescription = "Hủy ghim",
                        size = 42.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                HomieGlassButton(
                    text = "Ghim tin đăng",
                    onClick = { pinOpen = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun MemberChip(user: User, isLeader: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        HomieAvatar(
            name = user.displayName,
            photoUrl = user.avatarUrl.ifBlank { null },
            size = 48.dp,
            showGradientRing = isLeader,
            isVerified = user.verificationStatus == VerificationStatus.VERIFIED
        )
        Text(
            text = user.displayName,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isLeader) {
            Text(
                text = "Trưởng nhóm",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateSquadDialog(
    partners: List<User>,
    dialog: CreateSquadState,
    onToggleMember: (String) -> Unit,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    val tokens = HomieTheme.tokens
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.sheetCornerRadius),
        containerColor = tokens.glassSurfaceElevated,
        title = { Text("Tạo nhóm", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomieGlassTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Tên nhóm"
                )
                Text(
                    text = "Chọn thành viên từ danh sách đã ghép (tối đa ${SQUAD_MAX_MEMBERS - 1} người)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (partners.isEmpty()) {
                    Text(
                        text = "Bạn chưa ghép đôi với ai.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    partners.forEach { user ->
                        val enabled = dialog.canSelect(user.uid)
                        HomieFilterChip(
                            label = user.displayName,
                            selected = user.uid in dialog.selectedIds,
                            onClick = { if (enabled) onToggleMember(user.uid) },
                            modifier = Modifier.alpha(if (enabled) 1f else 0.45f)
                        )
                    }
                }
                dialog.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            HomieGradientButton(text = "Tạo", onClick = { onCreate(name) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

private fun previewDetail() = SquadDetail(
    squad = Squad(
        id = "s1", name = "Nhóm tìm phòng Quận 7", leaderId = "demo_huy",
        memberIds = listOf("demo_huy", DEMO_USER_ID), pinnedListingIds = listOf("listing_q7_sunrise", "listing_q1_studio")
    ),
    members = listOf(FakeDataset.users[4], FakeDataset.users[0]),
    votesByListing = mapOf("listing_q7_sunrise" to 2, "listing_q1_studio" to 0),
    myVote = "listing_q7_sunrise"
)

@Preview(name = "Squad light", showBackground = true)
@Preview(name = "Squad dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SquadContentPreview() {
    HomieTheme {
        HomieAuroraBackground {
            SquadContent(
                state = SquadUiState(isLoading = false, squads = listOf(previewDetail())),
                onBack = {}, onOpenCreate = {}, onDismissCreate = {}, onToggleMember = {}, onCreate = {},
                onPin = { _, _ -> }, onVote = { _, _ -> }, onRetry = {}, onMessageShown = {}, onOpenHousehold = {}
            )
        }
    }
}
