package com.homie.app.feature.identity.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.AppNotification
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.feature.identity.ui.common.IdentityScaffold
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

    IdentityScaffold(
        title = "Trung tâm thông báo",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            if (state.unreadCount > 0) {
                TextButton(onClick = onMarkAllAsRead) {
                    Icon(Icons.Default.DoneAll, contentDescription = null)
                    Text(" Đọc hết")
                }
            }
            if (state.allNotifications.isNotEmpty()) {
                IconButton(onClick = { showDeleteAllConfirm = true }) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Xóa tất cả")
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
                    FilterChip(
                        selected = state.selectedCategory == key,
                        onClick = { onSelectCategory(key) },
                        label = { Text(label) }
                    )
                }
            }

            when {
                state.isLoading -> LoadingState()
                state.filteredNotifications.isEmpty() -> EmptyState("Không có thông báo nào trong mục này.")
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.filteredNotifications, key = { it.id }) { item ->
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
            }
        }
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text("Xoá tất cả thông báo?") },
            text = { Text("Thao tác này sẽ xoá toàn bộ danh sách thông báo hiện có.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteAllConfirm = false
                        onDeleteAll()
                    }
                ) { Text("Xoá tất cả") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun NotificationCard(
    notification: AppNotification,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val containerColor = if (notification.isRead) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    }
    OutlinedCard(
        onClick = onClick,
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = if (notification.isRead) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (notification.isRead) FontWeight.Medium else FontWeight.Bold
                )
                Text(
                    text = notification.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatRelativeTime(notification.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Xóa")
            }
        }
    }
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
