package com.homie.app.feature.matching.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Match
import com.homie.app.core.model.MatchRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieMatchBadge
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.core.ui.theme.LocalBottomNavInset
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
    val bottomNavInset = LocalBottomNavInset.current
    val listBottomPadding = bottomNavInset + 16.dp

    HomieScaffold(
        title = "Nhắn tin",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Shortcuts(onNavigate)

            val tabOptions = MatchesTab.entries.map { tab ->
                val baseLabel = when (tab) {
                    MatchesTab.MATCHED -> "Tin nhắn"
                    MatchesTab.RECEIVED -> "Lời mời"
                    MatchesTab.SENT -> "Đã gửi"
                }
                val count = when (tab) {
                    MatchesTab.MATCHED -> state.matches.size
                    MatchesTab.RECEIVED -> state.received.count { it.request.status == RequestStatus.PENDING }
                        .takeIf { it > 0 } ?: state.received.size
                    MatchesTab.SENT -> state.sent.size
                }
                if (count > 0 && !state.isLoading) "$baseLabel ($count)" else baseLabel
            }

            HomieSegmentedControl(
                options = tabOptions,
                selectedIndex = state.selectedTab.ordinal,
                onSelect = { index -> onSelectTab(MatchesTab.entries[index]) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            val error = state.errorMessage
            when {
                state.isLoading -> LoadingState(Modifier.weight(1f).padding(bottom = bottomNavInset))
                error != null -> ErrorState(error, onRetry, Modifier.weight(1f).padding(bottom = bottomNavInset))
                else -> when (state.selectedTab) {
                    MatchesTab.MATCHED -> MatchedList(
                        items = state.matches,
                        bottomPadding = listBottomPadding,
                        onOpenChat = onOpenChat,
                        onOpenProfile = { uid -> onNavigate(HomieRoutes.userCompatibility(uid)) },
                        onUnmatch = { unmatchTarget = it },
                        modifier = Modifier.weight(1f)
                    )
                    MatchesTab.RECEIVED -> RequestList(
                        items = state.received,
                        emptyMessage = "Chưa có lời mời ghép đôi nào gửi tới bạn",
                        bottomPadding = listBottomPadding,
                        onOpenProfile = { uid -> onNavigate(HomieRoutes.userCompatibility(uid)) },
                        modifier = Modifier.weight(1f)
                    ) { item ->
                        if (item.request.status == RequestStatus.PENDING) {
                            HomieGlassButton(
                                text = "Từ chối",
                                onClick = { onDecline(item.request.id) }
                            )
                            HomieGradientButton(
                                text = "Chấp nhận",
                                onClick = { onAccept(item.request.id) }
                            )
                        }
                    }
                    MatchesTab.SENT -> RequestList(
                        items = state.sent,
                        emptyMessage = "Bạn chưa gửi lời mời ghép đôi nào",
                        bottomPadding = listBottomPadding,
                        onOpenProfile = { uid -> onNavigate(HomieRoutes.userCompatibility(uid)) },
                        modifier = Modifier.weight(1f)
                    ) { item ->
                        if (item.request.status == RequestStatus.PENDING) {
                            HomieGlassButton(
                                text = "Thu hồi",
                                onClick = { onWithdraw(item.request.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    unmatchTarget?.let { target ->
        HomieConfirmDialog(
            title = "Huỷ ghép với ${target.otherUser.displayName}?",
            message = "Người này sẽ biến mất khỏi danh sách Tin nhắn của bạn.",
            confirmLabel = "Huỷ ghép",
            dismissLabel = "Giữ lại",
            isDestructive = true,
            onConfirm = {
                onUnmatch(target.match.id)
                unmatchTarget = null
            },
            onDismiss = { unmatchTarget = null }
        )
    }
}

/** New matches horizontal strip + frosted glass conversation cards. */
@Composable
private fun MatchedList(
    items: List<MatchItem>,
    bottomPadding: Dp,
    onOpenChat: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onUnmatch: (MatchItem) -> Unit,
    modifier: Modifier
) {
    if (items.isEmpty()) {
        EmptyState(
            message = "Chưa có ai ghép đôi với bạn. Hãy thử Ghép đôi ngay nhé!",
            icon = Icons.Rounded.ChatBubbleOutline,
            modifier = modifier.padding(bottom = bottomPadding)
        )
        return
    }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "new_matches_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ghép đôi mới",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items, key = { "strip_${it.match.id}" }) { item ->
                        NewMatchAvatarItem(
                            item = item,
                            onClick = { onOpenChat(item.conversationId) }
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Cuộc trò chuyện",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        items(items, key = { it.match.id }) { item ->
            var menuOpen by remember { mutableStateOf(false) }
            val tokens = HomieTheme.tokens
            HomieGlassCard(
                onClick = { onOpenChat(item.conversationId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box {
                        HomieAvatar(
                            name = item.otherUser.displayName,
                            photoUrl = item.otherUser.avatarUrl.ifBlank { null },
                            size = 50.dp,
                            isVerified = item.otherUser.verificationStatus == VerificationStatus.VERIFIED
                        )
                        // Crisp unread / active conversation indicator dot
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(tokens.accentStart)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = item.otherUser.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.otherUser.schoolOrCompany.ifBlank { "Nhấn để mở trò chuyện" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HomieMatchBadge(percent = item.match.compatibilityScore)
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Tuỳ chọn cho ${item.otherUser.displayName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
        }
    }
}

@Composable
private fun NewMatchAvatarItem(item: MatchItem, onClick: () -> Unit) {
    val firstName = item.otherUser.displayName.trim().split(" ").lastOrNull().orEmpty()
        .ifBlank { item.otherUser.displayName }
    Column(
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HomieAvatar(
            name = item.otherUser.displayName,
            photoUrl = item.otherUser.avatarUrl.ifBlank { null },
            size = 56.dp,
            showGradientRing = true,
            isVerified = item.otherUser.verificationStatus == VerificationStatus.VERIFIED
        )
        Text(
            text = firstName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RequestList(
    items: List<MatchRequestItem>,
    emptyMessage: String,
    bottomPadding: Dp,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier,
    actions: @Composable (MatchRequestItem) -> Unit
) {
    if (items.isEmpty()) {
        EmptyState(
            message = emptyMessage,
            icon = Icons.Rounded.MarkEmailUnread,
            modifier = modifier.padding(bottom = bottomPadding)
        )
        return
    }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.request.id }) { item ->
            HomieGlassCard(
                onClick = { onOpenProfile(item.otherUser.uid) },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HomieAvatar(
                            name = item.otherUser.displayName,
                            photoUrl = item.otherUser.avatarUrl.ifBlank { null },
                            size = 50.dp,
                            showGradientRing = item.request.status == RequestStatus.PENDING,
                            isVerified = item.otherUser.verificationStatus == VerificationStatus.VERIFIED
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.otherUser.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            RequestStatusPill(item.request.status)
                        }
                        HomieMatchBadge(item.request.compatibilityScore)
                    }
                    if (item.request.status == RequestStatus.PENDING) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            actions(item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestStatusPill(status: String) {
    val colors = MaterialTheme.colorScheme
    val tokens = HomieTheme.tokens
    val (container, content) = when (status) {
        RequestStatus.PENDING -> colors.tertiaryContainer to colors.onTertiaryContainer
        RequestStatus.ACCEPTED -> tokens.successContainer to tokens.onSuccessContainer
        else -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    HomieStatusPill(statusLabel(status), container, content)
}

/** Frosted glass shortcut strip to Matching sub-screens without a bottom-nav tab. */
@Composable
private fun Shortcuts(onNavigate: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ShortcutTile(Icons.Rounded.Event, "Lịch hẹn") { onNavigate(HomieRoutes.APPOINTMENTS) }
        ShortcutTile(Icons.Rounded.Groups, "Nhóm") { onNavigate(HomieRoutes.SQUAD) }
        ShortcutTile(Icons.Rounded.StarOutline, "Đánh giá") { onNavigate(HomieRoutes.REVIEWS) }
        ShortcutTile(Icons.Rounded.AutoAwesome, "Trợ lý AI") { onNavigate(HomieRoutes.AI_ASSISTANT) }
    }
}

@Composable
private fun RowScope.ShortcutTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    val tokens = HomieTheme.tokens
    Surface(
        onClick = onClick,
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(18.dp),
        color = tokens.glassSurface,
        border = BorderStroke(1.dp, tokens.glassBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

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
        HomieAuroraBackground {
            MatchesContent(
                state = previewState(MatchesTab.MATCHED),
                onSelectTab = {}, onAccept = {}, onDecline = {}, onWithdraw = {}, onUnmatch = {},
                onOpenChat = {}, onRetry = {}, onMessageShown = {}, onNavigate = {}
            )
        }
    }
}
