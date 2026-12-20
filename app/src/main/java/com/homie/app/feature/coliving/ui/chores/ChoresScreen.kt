package com.homie.app.feature.coliving.ui

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Chore
import com.homie.app.core.model.Household
import com.homie.app.core.model.User
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.coliving.domain.ChoreLeaderboardEntry

private enum class ChoresTab(val label: String) {
    SCHEDULE("Lịch tuần"),
    RANKING("Xếp hạng")
}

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
    var selectedTab by rememberSaveable { mutableStateOf(ChoresTab.SCHEDULE) }
    var deletingChore by remember { mutableStateOf<Chore?>(null) }
    val tokens = HomieTheme.tokens

    HomieScaffold(
        title = "Lịch việc nhà",
        subtitle = state.household?.name,
        onBack = onBack,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        floatingActionButton = {
            if (state.household != null) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(10.dp, CircleShape, ambientColor = tokens.accentStart, spotColor = tokens.accentStart)
                        .clip(CircleShape)
                        .background(tokens.accentGradient)
                        .clickable(onClick = onOpenCreateDialog),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Tạo việc nhà",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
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
            else -> {
                val memberById = remember(state.members) { state.members.associateBy { it.uid } }
                val scheduledDays = remember(state.chores) { state.chores.map { it.dayOfWeek }.toSet() }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    HomieSegmentedControl(
                        options = listOf(
                            "Lịch tuần (${state.chores.size})",
                            ChoresTab.RANKING.label
                        ),
                        selectedIndex = selectedTab.ordinal,
                        onSelect = { idx -> selectedTab = ChoresTab.entries[idx] },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    when (selectedTab) {
                        ChoresTab.SCHEDULE -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    WeeklyDaySelectorGlassCard(
                                        selectedDay = state.selectedDayOfWeek,
                                        totalCount = state.chores.size,
                                        scheduledDays = scheduledDays,
                                        onSelectDay = onSelectDay
                                    )
                                }

                                if (state.filteredChores.isEmpty()) {
                                    item {
                                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = if (state.selectedDayOfWeek == null) {
                                                    "Chưa có việc nhà nào được tạo trong phòng."
                                                } else {
                                                    "Không có việc nhà nào được xếp vào ngày này."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    items(state.filteredChores, key = { it.id }) { chore ->
                                        val assignee = memberById[chore.assignedUserId]
                                        val assigneeName = assignee?.displayName ?: "Thành viên"
                                        val rotationNames = chore.rotationOrder
                                            .mapNotNull { memberById[it]?.displayName }
                                            .joinToString(" → ")
                                        ChoreCard(
                                            chore = chore,
                                            assignee = assignee,
                                            assigneeName = assigneeName,
                                            isMyTurn = chore.assignedUserId == state.currentUserId,
                                            rotationLabel = rotationNames,
                                            onComplete = { onOpenCompleteDialog(chore) },
                                            onRemind = { onRemindChore(chore) },
                                            onDelete = { deletingChore = chore }
                                        )
                                    }
                                }
                            }
                        }

                        ChoresTab.RANKING -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item {
                                    LeaderboardCard(entries = state.leaderboard)
                                }

                                item {
                                    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(
                                                text = "Lịch sử hoàn thành gần đây",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (state.logs.isEmpty()) {
                                                Text(
                                                    text = "Chưa có lượt hoàn thành nào được ghi nhận.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                val recent = state.logs.take(10)
                                                recent.forEachIndexed { idx, log ->
                                                    val user = memberById[log.completedByUserId]
                                                    val who = user?.displayName ?: "Thành viên"
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.CheckCircle,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp),
                                                            tint = tokens.success
                                                        )
                                                        Text(
                                                            text = "$who đã xong \"${log.choreTitle}\"",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (!log.proofImageUrl.isNullOrBlank()) {
                                                            Icon(
                                                                Icons.Rounded.CameraAlt,
                                                                contentDescription = "Có ảnh minh chứng",
                                                                modifier = Modifier.size(16.dp),
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                    if (idx < recent.lastIndex) {
                                                        HorizontalDivider(
                                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                        )
                                                    }
                                                }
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

                deletingChore?.let { chore ->
                    HomieConfirmDialog(
                        title = "Xoá việc nhà?",
                        message = "Xoá lịch \"${chore.title}\" khỏi danh sách trực nhật của phòng?",
                        confirmLabel = "Xoá",
                        isDestructive = true,
                        onConfirm = {
                            onDeleteChore(chore.id)
                            deletingChore = null
                        },
                        onDismiss = { deletingChore = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyDaySelectorGlassCard(
    selectedDay: Int?,
    totalCount: Int,
    scheduledDays: Set<Int>,
    onSelectDay: (Int?) -> Unit
) {
    val tokens = HomieTheme.tokens
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedDay == null) "Cả tuần ($totalCount việc)" else dayOfWeekLabel(selectedDay),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                HomieGlassPill(
                    onClick = { onSelectDay(null) },
                    containerColor = if (selectedDay == null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        tokens.glassSurface
                    }
                ) {
                    Text(
                        text = "Tất cả",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedDay == null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..7).forEach { day ->
                    val isSelected = selectedDay == day
                    val hasChores = day in scheduledDays
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (isSelected) {
                                    Modifier.background(tokens.accentGradient)
                                } else {
                                    Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                }
                            )
                            .clickable { onSelectDay(if (isSelected) null else day) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = dayOfWeekShort(day),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected && hasChores -> Color.White
                                            hasChores -> MaterialTheme.colorScheme.primary
                                            else -> Color.Transparent
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardCard(entries: List<ChoreLeaderboardEntry>) {
    val maxCount = entries.maxOfOrNull { it.completedCount }?.coerceAtLeast(1) ?: 1
    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Bảng xếp hạng tháng này",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (entries.isEmpty()) {
                Text(
                    text = "Chưa có dữ liệu xếp hạng.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                entries.forEachIndexed { idx, entry ->
                    val (rankBg, rankFg) = when (idx) {
                        0 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                        1 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HomieStatusPill(
                                text = "#${idx + 1}",
                                containerColor = rankBg,
                                contentColor = rankFg
                            )
                            HomieAvatar(
                                name = entry.user.displayName,
                                photoUrl = entry.user.avatarUrl,
                                size = 34.dp,
                                isVerified = entry.user.verificationStatus == VerificationStatus.VERIFIED
                            )
                            Text(
                                text = entry.user.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entry.completedCount} việc",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OceanGradientProgressBar(
                            progress = entry.completedCount.toFloat() / maxCount.toFloat(),
                            height = 6.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoreCard(
    chore: Chore,
    assignee: User?,
    assigneeName: String,
    isMyTurn: Boolean,
    rotationLabel: String,
    onComplete: () -> Unit,
    onRemind: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isMyTurn) scheme.primary.copy(alpha = 0.45f) else HomieTheme.tokens.glassBorder
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomieStatusPill(
                    text = dayOfWeekLabel(chore.dayOfWeek),
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer
                )
                if (isMyTurn) {
                    HomieStatusPill(
                        text = "Lượt của bạn",
                        containerColor = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Xoá việc",
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = chore.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomieAvatar(
                    name = assigneeName,
                    photoUrl = assignee?.avatarUrl,
                    size = 34.dp,
                    showGradientRing = isMyTurn,
                    isVerified = assignee?.verificationStatus == VerificationStatus.VERIFIED
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Phụ trách: $assigneeName",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary
                    )
                    if (rotationLabel.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Autorenew,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = scheme.onSurfaceVariant
                            )
                            Text(
                                text = rotationLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomieGradientButton(
                    text = "Xong & xoay lượt",
                    onClick = onComplete,
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                HomieGlassButton(
                    text = "Nhắc",
                    onClick = onRemind,
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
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
    val tokens = HomieTheme.tokens
    var title by remember { mutableStateOf("") }
    var selectedDay by remember { mutableStateOf(1) }
    val selectedOrder = remember(members) {
        mutableStateListOf<String>().apply { addAll(members.map { it.uid }) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.sheetCornerRadius),
        containerColor = tokens.glassSurfaceElevated,
        title = { Text("Tạo việc nhà lặp hàng tuần", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomieGlassTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Tên công việc",
                    singleLine = true
                )
                Text("Ngày lặp lại trong tuần", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1..7).toList()) { day ->
                        HomieFilterChip(
                            label = dayOfWeekShort(day),
                            selected = selectedDay == day,
                            onClick = { selectedDay = day }
                        )
                    }
                }
                Text("Thành viên luân phiên", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(members, key = { it.uid }) { m ->
                        val included = m.uid in selectedOrder
                        HomieFilterChip(
                            label = m.displayName,
                            selected = included,
                            onClick = {
                                if (included) selectedOrder.remove(m.uid) else selectedOrder.add(m.uid)
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            HomieGradientButton(
                text = "Tạo",
                enabled = title.isNotBlank() && selectedOrder.isNotEmpty(),
                onClick = { onConfirm(title.trim(), selectedDay, selectedOrder.toList()) }
            )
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
    val tokens = HomieTheme.tokens
    var proofUri by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) proofUri = uri.toString()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.sheetCornerRadius),
        containerColor = tokens.glassSurfaceElevated,
        title = { Text("Hoàn thành \"${chore.title}\"", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Sau khi xác nhận, lượt tiếp theo sẽ tự động chuyển sang thành viên kế tiếp trong vòng luân phiên.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HomieGlassButton(
                    text = if (proofUri == null) "Đính kèm ảnh minh chứng" else "Đã chọn ảnh minh chứng ✓",
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
            }
        },
        confirmButton = {
            HomieGradientButton(
                text = "Xác nhận xong",
                onClick = { onConfirm(proofUri) }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
    )
}

@Preview(name = "Chores Light", showBackground = true)
@Preview(name = "Chores Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ChoresPreview() {
    val members = FakeDataset.users.take(3)
    HomieTheme {
        HomieAuroraBackground {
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
}
