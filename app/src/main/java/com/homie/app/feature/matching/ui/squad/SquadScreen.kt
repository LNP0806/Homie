package com.homie.app.feature.matching.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Squad
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.EmptyStateAction
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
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
    MatchingScaffold(
        title = "Nhóm ở ghép",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            TextButton(onClick = onOpenHousehold) { Text("Không gian phòng") }
        },
        floatingActionButton = {
            if (showContent) {
                ExtendedFloatingActionButton(
                    onClick = onOpenCreate,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Tạo nhóm") }
                )
            }
        }
    ) { padding ->
        Surface(modifier = Modifier.fillMaxSize().padding(padding)) {
            val error = state.errorMessage
            when {
                state.isLoading -> LoadingState()
                error != null -> ErrorState(error, onRetry)
                state.squads.isEmpty() -> EmptyState(
                    message = "Bạn chưa thuộc nhóm nào",
                    action = EmptyStateAction("Tạo nhóm", onOpenCreate)
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(detail.squad.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                StatusPill(
                    "${detail.members.size}/$SQUAD_MAX_MEMBERS người",
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                detail.members.forEach { member ->
                    MemberChip(member.displayName, isLeader = member.uid == detail.squad.leaderId)
                }
            }
            HorizontalDivider()
            Text("Tin đăng đã ghim", style = MaterialTheme.typography.titleSmall)
            if (detail.squad.pinnedListingIds.isEmpty()) {
                Text(
                    "Chưa ghim tin nào",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val totalMembers = detail.squad.memberIds.size.coerceAtLeast(detail.members.size).coerceAtLeast(1)
            detail.squad.pinnedListingIds.forEach { id ->
                val votes = detail.votesByListing[id] ?: 0
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(id, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        LinearProgressIndicator(
                            progress = { (votes.toFloat() / totalMembers).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            "$votes/$totalMembers phiếu",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (detail.myVote == id) {
                        StatusPill("Bạn đã chọn", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    } else {
                        OutlinedButton(onClick = { onVote(detail.squad.id, id) }) { Text("Bình chọn") }
                    }
                }
            }
            if (pinOpen) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = listingId,
                        onValueChange = { listingId = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("Mã tin đăng") },
                        singleLine = true
                    )
                    Button(
                        enabled = listingId.isNotBlank(),
                        onClick = {
                            onPin(detail.squad.id, listingId.trim())
                            listingId = ""
                            pinOpen = false
                        }
                    ) { Text("Ghim") }
                    IconButton(onClick = {
                        listingId = ""
                        pinOpen = false
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Hủy ghim")
                    }
                }
            } else {
                TextButton(onClick = { pinOpen = true }) {
                    Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Ghim tin đăng", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun MemberChip(name: String, isLeader: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        UserAvatar(name, size = 48)
        Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        if (isLeader) {
            Text("Trưởng nhóm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateSquadDialog(
    partners: List<com.homie.app.core.model.User>,
    dialog: CreateSquadState,
    onToggleMember: (String) -> Unit,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tạo nhóm") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Tên nhóm") }, singleLine = true)
                Text(
                    "Chọn thành viên từ danh sách đã ghép (tối đa ${SQUAD_MAX_MEMBERS - 1} người)",
                    style = MaterialTheme.typography.bodySmall
                )
                if (partners.isEmpty()) Text("Bạn chưa ghép đôi với ai.", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    partners.forEach { user ->
                        FilterChip(
                            selected = user.uid in dialog.selectedIds,
                            onClick = { onToggleMember(user.uid) },
                            enabled = dialog.canSelect(user.uid),
                            label = { Text(user.displayName) }
                        )
                    }
                }
                dialog.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { Button(onClick = { onCreate(name) }) { Text("Tạo") } },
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
        Surface {
            SquadContent(
                state = SquadUiState(isLoading = false, squads = listOf(previewDetail())),
                onBack = {}, onOpenCreate = {}, onDismissCreate = {}, onToggleMember = {}, onCreate = {},
                onPin = { _, _ -> }, onVote = { _, _ -> }, onRetry = {}, onMessageShown = {}, onOpenHousehold = {}
            )
        }
    }
}
