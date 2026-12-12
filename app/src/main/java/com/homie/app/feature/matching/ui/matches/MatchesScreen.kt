package com.homie.app.feature.matching.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import com.homie.app.navigation.HomieRoutes

@Composable
fun MatchesAndRequestsScreen(onNavigate: (String) -> Unit) {
    val viewModel: MatchesViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
            TabRow(selectedTabIndex = state.selectedTab.ordinal) {
                MatchesTab.entries.forEach { tab ->
                    Tab(
                        selected = tab == state.selectedTab,
                        onClick = { onSelectTab(tab) },
                        text = { Text(tab.label) }
                    )
                }
            }
            val error = state.errorMessage
            when {
                state.isLoading -> LoadingState(Modifier.weight(1f))
                error != null -> ErrorState(error, onRetry, Modifier.weight(1f))
                else -> when (state.selectedTab) {
                    MatchesTab.MATCHED -> MatchedList(state.matches, onOpenChat, { unmatchTarget = it }, Modifier.weight(1f))
                    MatchesTab.RECEIVED -> RequestList(
                        items = state.received,
                        emptyMessage = "Chưa có yêu cầu nào gửi tới bạn",
                        modifier = Modifier.weight(1f)
                    ) { item ->
                        if (item.request.status == RequestStatus.PENDING) {
                            Button(onClick = { onAccept(item.request.id) }) { Text("Chấp nhận") }
                            OutlinedButton(onClick = { onDecline(item.request.id) }) { Text("Từ chối") }
                        }
                    }
                    MatchesTab.SENT -> RequestList(
                        items = state.sent,
                        emptyMessage = "Bạn chưa gửi yêu cầu nào",
                        modifier = Modifier.weight(1f)
                    ) { item ->
                        if (item.request.status == RequestStatus.PENDING) {
                            OutlinedButton(onClick = { onWithdraw(item.request.id) }) { Text("Thu hồi") }
                        }
                    }
                }
            }
            QuickLinks(onNavigate)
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

@Composable
private fun MatchedList(
    items: List<MatchItem>,
    onOpenChat: (String) -> Unit,
    onUnmatch: (MatchItem) -> Unit,
    modifier: Modifier
) {
    if (items.isEmpty()) {
        EmptyState(message = "Chưa có ai ghép đôi với bạn. Hãy thử Ghép đôi ở tab khám phá!", modifier = modifier)
        return
    }
    LazyColumn(modifier = modifier, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.match.id }) { item ->
            Card(modifier = Modifier.fillMaxWidth().clickable { onOpenChat(item.conversationId) }) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatar(item.otherUser.displayName)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.otherUser.displayName, style = MaterialTheme.typography.titleMedium)
                        Text("Nhấn để mở trò chuyện", style = MaterialTheme.typography.bodySmall)
                    }
                    ScoreBadge(item.match.compatibilityScore)
                    TextButton(onClick = { onUnmatch(item) }) { Text("Huỷ ghép") }
                }
            }
        }
    }
}

@Composable
private fun RequestList(
    items: List<MatchRequestItem>,
    emptyMessage: String,
    modifier: Modifier,
    actions: @Composable (MatchRequestItem) -> Unit
) {
    if (items.isEmpty()) {
        EmptyState(message = emptyMessage, modifier = modifier)
        return
    }
    LazyColumn(modifier = modifier, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.request.id }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        UserAvatar(item.otherUser.displayName)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.otherUser.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(statusLabel(item.request.status), style = MaterialTheme.typography.bodySmall)
                        }
                        ScoreBadge(item.request.compatibilityScore)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions(item) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLinks(onNavigate: (String) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AssistChip(onClick = { onNavigate(HomieRoutes.APPOINTMENTS) }, label = { Text("Lịch hẹn xem phòng") })
        AssistChip(onClick = { onNavigate(HomieRoutes.SQUAD) }, label = { Text("Nhóm ở ghép") })
        AssistChip(onClick = { onNavigate(HomieRoutes.REVIEWS) }, label = { Text("Đánh giá") })
        AssistChip(onClick = { onNavigate(HomieRoutes.AI_ASSISTANT) }, label = { Text("Trợ lý AI") })
    }
}

private val ListPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)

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
