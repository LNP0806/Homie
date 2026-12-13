package com.homie.app.feature.coliving.ui

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Chore
import com.homie.app.core.model.Household
import com.homie.app.core.model.User
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.coliving.domain.ChoreLeaderboardEntry

@Composable
fun ChoresScreen(
    onBack: () -> Unit,
    viewModel: ChoresViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ChoresContent(
        state = state,
        onBack = onBack,
        onSelectDay = viewModel::selectDay,
        onOpenCreateDialog = viewModel::openCreateDialog,
        onDismissCreateDialog = viewModel::dismissCreateDialog,
        onCreateChore = viewModel::createChore,
        onDeleteChore = viewModel::deleteChore,
        onOpenCompleteDialog = viewModel::openCompleteDialog,
        onDismissCompleteDialog = viewModel::dismissCompleteDialog,
        onCompleteChore = viewModel::completeChore,
        onRemindChore = viewModel::remindChore,
        onMessageShown = viewModel::onMessageShown,
        onRetry = viewModel::retry
    )
}

@Composable
internal fun ChoresContent(
    state: ChoresUiState,
    onBack: () -> Unit,
    onSelectDay: (Int?) -> Unit,
    onOpenCreateDialog: () -> Unit,
    onDismissCreateDialog: () -> Unit,
    onCreateChore: (String, Int, List<String>) -> Unit,
    onDeleteChore: (String) -> Unit,
    onOpenCompleteDialog: (Chore) -> Unit,
    onDismissCompleteDialog: () -> Unit,
    onCompleteChore: (Chore, String?) -> Unit,
    onRemindChore: (Chore) -> Unit,
    onMessageShown: () -> Unit,
    onRetry: () -> Unit
) {
    ColivingScaffold(
        title = "Lịch việc nhà",
        onBack = onBack,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        floatingActionButton = {
            if (state.household != null) {
                FloatingActionButton(onClick = onOpenCreateDialog) {
                    Icon(Icons.Default.Add, contentDescription = "Tạo việc nhà")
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
            else -> {
                val memberById = remember(state.members) { state.members.associateBy { it.uid } }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Monthly Leaderboard
                    item {
                        LeaderboardCard(entries = state.leaderboard)
                    }

                    // Day of week filter
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = state.selectedDayOfWeek == null,
                                    onClick = { onSelectDay(null) },
                                    label = { Text("Cả tuần (${state.chores.size})") }
                                )
                            }
                            items((1..7).toList()) { day ->
                                FilterChip(
                                    selected = state.selectedDayOfWeek == day,
                                    onClick = { onSelectDay(day) },
                                    label = { Text(dayOfWeekShort(day)) }
                                )
                            }
                        }
                    }

                    // Chores list
                    if (state.filteredChores.isEmpty()) {
                        item {
                            Text(
                                text = "Không có việc nhà nào được xếp vào ngày này.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(state.filteredChores, key = { it.id }) { chore ->
                            val assignee = memberById[chore.assignedUserId]?.displayName ?: "Thành viên"
                            val rotationNames = chore.rotationOrder
                                .mapNotNull { memberById[it]?.displayName }
                                .joinToString(" → ")
                            ChoreCard(
                                chore = chore,
                                assigneeName = assignee,
                                rotationLabel = rotationNames,
                                onComplete = { onOpenCompleteDialog(chore) },
                                onRemind = { onRemindChore(chore) },
                                onDelete = { onDeleteChore(chore.id) }
                            )
                        }
                    }

                    // Recent completion logs
                    if (state.logs.isNotEmpty()) {
                        item {
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Lịch sử hoàn thành gần đây",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    state.logs.take(6).forEach { log ->
                                        val who = memberById[log.completedByUserId]?.displayName ?: "Thành viên"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "$who đã xong \"${log.choreTitle}\"",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (!log.proofImageUrl.isNullOrBlank()) {
                                                Icon(
                                                    Icons.Default.CameraAlt,
                                                    contentDescription = "Có ảnh minh chứng",
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.showCreateDialog) {
                    CreateChoreDialog(
                        members = state.members,
                        onDismiss = onDismissCreateDialog,
                        onConfirm = onCreateChore
                    )
                }

                state.completingChore?.let { chore ->
                    CompleteChoreDialog(
                        chore = chore,
                        onDismiss = onDismissCompleteDialog,
                        onConfirm = { proof -> onCompleteChore(chore, proof) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardCard(entries: List<ChoreLeaderboardEntry>) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Bảng xếp hạng \"Người chăm nhất tháng\"",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            entries.forEachIndexed { idx, entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.width(28.dp)
                        )
                        MemberAvatar(entry.user.displayName, size = 28)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = entry.user.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Text(
                        text = "${entry.completedCount} việc",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoreCard(
    chore: Chore,
    assigneeName: String,
    rotationLabel: String,
    onComplete: () -> Unit,
    onRemind: () -> Unit,
    onDelete: () -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = dayOfWeekLabel(chore.dayOfWeek),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = chore.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Xoá việc", modifier = Modifier.size(18.dp))
                }
            }

            Text(
                text = "Lượt hiện tại: $assigneeName",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )

            if (rotationLabel.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Repeat,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Luân phiên: $rotationLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onComplete, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hoàn thành")
                }
                OutlinedButton(onClick = onRemind) {
                    Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nhắc")
                }
            }
        }
    }
}

@Composable
private fun CreateChoreDialog(
    members: List<User>,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedDay by remember { mutableStateOf(1) }
    val selectedOrder = remember(members) {
        mutableStateListOf<String>().apply { addAll(members.map { it.uid }) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tạo việc nhà lặp hàng tuần") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tên công việc") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Ngày lặp lại trong tuần", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1..7).toList()) { day ->
                        FilterChip(
                            selected = selectedDay == day,
                            onClick = { selectedDay = day },
                            label = { Text(dayOfWeekShort(day)) }
                        )
                    }
                }
                Text("Thành viên luân phiên", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(members, key = { it.uid }) { m ->
                        val included = m.uid in selectedOrder
                        FilterChip(
                            selected = included,
                            onClick = {
                                if (included) selectedOrder.remove(m.uid) else selectedOrder.add(m.uid)
                            },
                            label = { Text(m.displayName) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title, selectedDay, selectedOrder.toList()) }) {
                Text("Tạo")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
    )
}

@Composable
private fun CompleteChoreDialog(
    chore: Chore,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit
) {
    var proofUri by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) proofUri = uri.toString()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hoàn thành \"${chore.title}\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sau khi xác nhận, lượt tiếp theo sẽ tự động chuyển sang thành viên kế tiếp trong vòng luân phiên.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (proofUri == null) "Đính kèm ảnh minh chứng (tuỳ chọn)" else "Đã chọn ảnh minh chứng ✓")
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(proofUri) }) { Text("Xác nhận xong") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
    )
}

@Preview(name = "Chores Light", showBackground = true)
@Preview(name = "Chores Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ChoresPreview() {
    val members = FakeDataset.users.take(3)
    HomieTheme {
        ChoresContent(
            state = ChoresUiState(
                isLoading = false,
                currentUserId = DEMO_USER_ID,
                household = Household(id = "h1", name = "Phòng 402", memberIds = members.map { it.uid }),
                members = members,
                chores = listOf(
                    Chore("c1", "h1", "Quét & lau sàn", DEMO_USER_ID, members.map { it.uid }, 1)
                ),
                leaderboard = members.mapIndexed { i, u -> ChoreLeaderboardEntry(u, 3 - i) }
            ),
            onBack = {},
            onSelectDay = {},
            onOpenCreateDialog = {},
            onDismissCreateDialog = {},
            onCreateChore = { _, _, _ -> },
            onDeleteChore = {},
            onOpenCompleteDialog = {},
            onDismissCompleteDialog = {},
            onCompleteChore = { _, _ -> },
            onRemindChore = {},
            onMessageShown = {},
            onRetry = {}
        )
    }
}
