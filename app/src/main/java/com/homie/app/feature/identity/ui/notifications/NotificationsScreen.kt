package com.homie.app.feature.identity.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.AppNotification
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.identity.ui.notifications.NotificationsUiState
import com.homie.app.feature.identity.ui.notifications.NotificationsViewModel

private val notificationCategories = listOf(
    "all" to "Tất cả",
    "match" to "Ghép đôi",
    "chat" to "Tin nhắn",
    "appointment" to "Lịch hẹn",
    "household" to "Phòng chung",
    "system" to "Hệ thống"
)

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val viewModel: NotificationsViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    NotificationsContent(
        state = state,
        onBack = onBack,
        onSelectCategory = viewModel::selectCategory,
        onMarkAsRead = viewModel::markAsRead,
        onMarkAllAsRead = viewModel::markAllAsRead,
        onDelete = viewModel::delete,
        onDeleteAll = viewModel::deleteAll,
        onOpenDeepLink = { route ->
            val clean = route?.trim().orEmpty()
            if (clean.isNotEmpty()) {
                runCatching { onNavigate(clean) }
            }
        },
        onMessageShown = viewModel::onMessageShown
    )
}

@Composable
internal fun NotificationsContent(
    state: NotificationsUiState,
    onBack: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onMarkAsRead: (String) -> Unit,
    onMarkAllAsRead: () -> Unit,
    onDelete: (String) -> Unit,
    onDeleteAll: () -> Unit,
    onOpenDeepLink: (String?) -> Unit,
    onMessageShown: () -> Unit
) {
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    HomieScaffold(
        title = "Trung tâm thông báo",
        subtitle = if (state.unreadCount > 0) "${state.unreadCount} chưa đọc" else "Đã cập nhật",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            if (state.unreadCount > 0) {
                HomieGlassPill(
                    onClick = onMarkAllAsRead,
                    elevated = true,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Đọc hết",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (state.allNotifications.isNotEmpty()) {
                HomieIconGlassButton(
                    onClick = { showDeleteAllConfirm = true },
                    contentDescription = "Xóa tất cả",
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(notificationCategories) { (key, label) ->
                    HomieFilterChip(
                        label = label,
                        selected = state.selectedCategory == key,
                        onClick = { onSelectCategory(key) }
                    )
                }
            }

            when {
                state.isLoading -> LoadingState()
                state.filteredNotifications.isEmpty() -> EmptyState(
                    message = "Không có thông báo nào trong mục này.",
                    icon = Icons.Rounded.NotificationsNone
                )
                else -> {
                    val unreadItems = state.filteredNotifications.filter { !it.isRead }
                    val readItems = state.filteredNotifications.filter { it.isRead }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (unreadItems.isNotEmpty()) {
                            item(key = "header_unread") {
                                NotificationGroupHeader(
                                    title = "Mới (${unreadItems.size})",
                                    highlight = true
                                )
                            }
                            items(unreadItems, key = { it.id }) { item ->
                                NotificationCard(
                                    notification = item,
                                    onClick = {
                                        if (!item.isRead) onMarkAsRead(item.id)
                                        onOpenDeepLink(item.deepLinkRoute)
                                    },
                                    onDelete = { onDelete(item.id) }
                                )
                            }
                        }

                        if (readItems.isNotEmpty()) {
                            item(key = "header_read") {
                                NotificationGroupHeader(
                                    title = if (unreadItems.isNotEmpty()) "Trước đó" else "Tất cả thông báo",
                                    highlight = false,
                                    modifier = Modifier.padding(top = if (unreadItems.isNotEmpty()) 8.dp else 0.dp)
                                )
                            }
                            items(readItems, key = { it.id }) { item ->
                                NotificationCard(
                                    notification = item,
                                    onClick = {
                                        if (!item.isRead) onMarkAsRead(item.id)
                                        onOpenDeepLink(item.deepLinkRoute)
                                    },
                                    onDelete = { onDelete(item.id) }
                                )
                            }
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }

    if (showDeleteAllConfirm) {
        HomieConfirmDialog(
            title = "Xoá tất cả thông báo?",
            message = "Thao tác này sẽ xoá toàn bộ danh sách thông báo hiện có.",
            confirmLabel = "Xoá tất cả",
            dismissLabel = "Hủy",
            isDestructive = true,
            onConfirm = {
                showDeleteAllConfirm = false
                onDeleteAll()
            },
            onDismiss = { showDeleteAllConfirm = false }
        )
    }
}

@Composable
private fun NotificationGroupHeader(
    title: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun NotificationCard(
    notification: AppNotification,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val visual = categoryVisual(notification.category)

    HomieGlassCard(
        onClick = onClick,
        elevated = !notification.isRead,
        borderColor = if (!notification.isRead) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
        } else {
            tokens.glassBorder
        },
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Category Icon Pill
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(visual.containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.contentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (!notification.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(tokens.accentGradient)
                        )
                    }
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (notification.isRead) FontWeight.Medium else FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = notification.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HomieStatusPill(
                        text = visual.label,
                        containerColor = visual.containerColor.copy(alpha = 0.7f),
                        contentColor = visual.contentColor
                    )
                    Text(
                        text = formatRelativeTime(notification.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Xóa",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

private data class CategoryVisual(
    val label: String,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color
)

@Composable
private fun categoryVisual(category: String): CategoryVisual = when (category) {
    "match" -> CategoryVisual(
        label = "Ghép đôi",
        icon = Icons.Rounded.Favorite,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
    "chat" -> CategoryVisual(
        label = "Tin nhắn",
        icon = Icons.Rounded.ChatBubble,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    )
    "appointment" -> CategoryVisual(
        label = "Lịch hẹn",
        icon = Icons.Rounded.Event,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    )
    "household" -> CategoryVisual(
        label = "Phòng chung",
        icon = Icons.Rounded.Groups,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    )
    else -> CategoryVisual(
        label = "Hệ thống",
        icon = Icons.Rounded.NotificationsActive,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun formatRelativeTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Vừa xong"
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    return when {
        minutes < 1 -> "Vừa xong"
        minutes < 60 -> "$minutes phút trước"
        minutes < 24 * 60 -> "${minutes / 60} giờ trước"
        else -> "${minutes / (24 * 60)} ngày trước"
    }
}
