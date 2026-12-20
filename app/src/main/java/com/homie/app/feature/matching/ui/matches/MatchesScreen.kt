package com.homie.app.feature.matching.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Match
import com.homie.app.core.model.MatchRequest
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.data.MatchItem
import com.homie.app.feature.matching.data.MatchRequestItem
import com.homie.app.feature.matching.data.RequestStatus
import com.homie.app.feature.matching.autopilot.AutopilotTabsHook
import com.homie.app.navigation.HomieRoutes

@Composable
fun MatchesAndRequestsScreen(onNavigate: (String) -> Unit) {
    val viewModel: MatchesViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AutopilotTabsHook(HomieRoutes.MATCHES_AND_REQUESTS, !state.isLoading, state.selectedTab.name.lowercase()) {
        viewModel.selectTab(MatchesTab.valueOf(it.uppercase()))
    }
    MatchesContent(
        state = state,
        onSelectTab = viewModel::selectTab,
        onAccept = viewModel::accept,
        onDecline = viewModel::decline,
        onWithdraw = viewModel::withdraw,
        onUnmatch = viewModel::unmatch,
        onOpenChat = { onNavigate(HomieRoutes.chat(it)) },
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown,
        onNavigate = onNavigate
    )
}

@Composable
fun MatchesContent(
    state: MatchesUiState,
    onSelectTab: (MatchesTab) -> Unit,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    onWithdraw: (String) -> Unit,
    onUnmatch: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit,
    onNavigate: (String) -> Unit
) {
    var unmatchTarget by remember { mutableStateOf<MatchItem?>(null) }
    MatchingScaffold(title = "Nhắn tin", userMessage = state.userMessage, onMessageShown = onMessageShown) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Shortcuts(onNavigate)
            PrimaryTabRow(selectedTabIndex = state.selectedTab.ordinal) {
                MatchesTab.entries.forEach { tab ->
                    val count = when (tab) {
                        MatchesTab.MATCHED -> state.matches.size
                        MatchesTab.RECEIVED -> state.received.size
                        MatchesTab.SENT -> state.sent.size
                    }
                    Tab(
                        selected = tab == state.selectedTab,
                        onClick = { onSelectTab(tab) },
                        text = { Text(if (count > 0 && !state.isLoading) "${tab.label} ($count)" else tab.label) }
                    )
                }
            }
            val error = state.errorMessage
            when {
                state.isLoading -> LoadingState(Modifier.weight(1f))
                error != null -> ErrorState(error, onRetry, Modifier.weight(1f))
                else -> when (state.selectedTab) {
                    MatchesTab.MATCHED -> MatchedList(
                        items = state.matches,
                        onOpenChat = onOpenChat,
                        onOpenProfile = { uid -> onNavigate(HomieRoutes.userCompatibility(uid)) },
                        onUnmatch = { unmatchTarget = it },
                        modifier = Modifier.weight(1f)
                    )
                    MatchesTab.RECEIVED -> RequestList(
                        items = state.received,
                        emptyMessage = "Chưa có yêu cầu nào gửi tới bạn",
                        onOpenProfile = { uid -> onNavigate(HomieRoutes.userCompatibility(uid)) },
                        modifier = Modifier.weight(1f)
                    ) { item ->
                        if (item.request.status == RequestStatus.PENDING) {
                            OutlinedButton(onClick = { onDecline(item.request.id) }) { Text("Từ chối") }
                            Button(onClick = { onAccept(item.request.id) }) { Text("Chấp nhận") }
                        }
                    }
                    MatchesTab.SENT -> RequestList(
                        items = state.sent,
                        emptyMessage = "Bạn chưa gửi yêu cầu nào",
                        onOpenProfile = { uid -> onNavigate(HomieRoutes.userCompatibility(uid)) },
                        modifier = Modifier.weight(1f)
                    ) { item ->
                        if (item.request.status == RequestStatus.PENDING) {
                            OutlinedButton(onClick = { onWithdraw(item.request.id) }) { Text("Thu hồi") }
                        }
                    }
                }
            }
        }
    }
    unmatchTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { unmatchTarget = null },
            title = { Text("Huỷ ghép với ${target.otherUser.displayName}?") },
            text = { Text("Người này sẽ biến mất khỏi danh sách Đã ghép.") },
            confirmButton = {
                Button(onClick = {
                    onUnmatch(target.match.id)
                    unmatchTarget = null
                }) { Text("Huỷ ghép") }
            },
            dismissButton = { TextButton(onClick = { unmatchTarget = null }) { Text("Giữ lại") } }
        )
    }
}

/** Compact list: tap a row to chat; the destructive unmatch hides behind the overflow menu. */
@Composable
private fun MatchedList(
    items: List<MatchItem>,
    onOpenChat: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onUnmatch: (MatchItem) -> Unit,
    modifier: Modifier
) {
    if (items.isEmpty()) {
        EmptyState(message = "Chưa có ai ghép đôi với bạn. Hãy thử Ghép đôi ở tab khám phá!", modifier = modifier)
        return
    }
    LazyColumn(modifier = modifier, contentPadding = PaddingValues(vertical = 8.dp)) {
        items(items, key = { it.match.id }) { item ->
            var menuOpen by remember { mutableStateOf(false) }
            ListItem(
                modifier = Modifier.clickable { onOpenChat(item.conversationId) },
                leadingContent = { UserAvatar(item.otherUser.displayName, size = 48) },
                headlineContent = { Text(item.otherUser.displayName, style = MaterialTheme.typography.titleMedium) },
                supportingContent = {
                    Text(
                        item.otherUser.schoolOrCompany.ifBlank { "Nhấn để mở trò chuyện" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScoreBadge(item.match.compatibilityScore)
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Tuỳ chọn cho ${item.otherUser.displayName}")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Xem hồ sơ") },
                                    onClick = {
                                        menuOpen = false
                                        onOpenProfile(item.otherUser.uid)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Huỷ ghép") },
                                    onClick = {
                                        menuOpen = false
                                        onUnmatch(item)
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun RequestList(
    items: List<MatchRequestItem>,
    emptyMessage: String,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier,
    actions: @Composable (MatchRequestItem) -> Unit
) {
    if (items.isEmpty()) {
        EmptyState(message = emptyMessage, modifier = modifier)
        return
    }
    LazyColumn(modifier = modifier, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.request.id }) { item ->
            Card(
                onClick = { onOpenProfile(item.otherUser.uid) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        UserAvatar(item.otherUser.displayName, size = 48)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.otherUser.displayName, style = MaterialTheme.typography.titleMedium)
                            RequestStatusPill(item.request.status)
                        }
                        ScoreBadge(item.request.compatibilityScore)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) { actions(item) }
                }
            }
        }
    }
}

@Composable
private fun RequestStatusPill(status: String) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (status) {
        RequestStatus.PENDING -> colors.tertiaryContainer to colors.onTertiaryContainer
        RequestStatus.ACCEPTED -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    StatusPill(statusLabel(status), container, content)
}

/** Entry points to the Matching sub-screens that have no bottom-nav tab. */
@Composable
private fun Shortcuts(onNavigate: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        ShortcutTile(Icons.Default.Event, "Lịch hẹn") { onNavigate(HomieRoutes.APPOINTMENTS) }
        ShortcutTile(Icons.Default.Groups, "Nhóm") { onNavigate(HomieRoutes.SQUAD) }
        ShortcutTile(Icons.Default.StarOutline, "Đánh giá") { onNavigate(HomieRoutes.REVIEWS) }
        ShortcutTile(Icons.Default.AutoAwesome, "Trợ lý AI") { onNavigate(HomieRoutes.AI_ASSISTANT) }
    }
}

@Composable
private fun RowScope.ShortcutTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.padding(10.dp).size(24.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

private val ListPadding = PaddingValues(16.dp)

internal fun statusLabel(status: String): String = when (status) {
    RequestStatus.PENDING -> "Đang chờ"
    RequestStatus.ACCEPTED -> "Đã chấp nhận"
    RequestStatus.DECLINED -> "Đã từ chối"
    RequestStatus.CANCELLED -> "Đã thu hồi"
    else -> status
}

private fun previewState(tab: MatchesTab): MatchesUiState {
    val linh = FakeDataset.users[1]
    val huy = FakeDataset.users[4]
    return MatchesUiState(
        isLoading = false,
        selectedTab = tab,
        matches = listOf(MatchItem(Match("m1", listOf(DEMO_USER_ID, huy.uid), compatibilityScore = 88), huy, "conv_1")),
        received = listOf(MatchRequestItem(MatchRequest("r1", linh.uid, DEMO_USER_ID, compatibilityScore = 95), linh)),
        sent = listOf(MatchRequestItem(MatchRequest("r2", DEMO_USER_ID, huy.uid, compatibilityScore = 88), huy))
    )
}

@Preview(name = "Matches light", showBackground = true)
@Preview(name = "Matches dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MatchesContentPreview() {
    HomieTheme {
        Surface {
            MatchesContent(
                state = previewState(MatchesTab.RECEIVED),
                onSelectTab = {}, onAccept = {}, onDecline = {}, onWithdraw = {}, onUnmatch = {},
                onOpenChat = {}, onRetry = {}, onMessageShown = {}, onNavigate = {}
            )
        }
    }
}
