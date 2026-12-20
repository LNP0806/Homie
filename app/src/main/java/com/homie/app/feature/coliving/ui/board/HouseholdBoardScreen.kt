package com.homie.app.feature.coliving.ui

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Household
import com.homie.app.core.model.User
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieDestructiveButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.core.ui.theme.LocalBottomNavInset
import com.homie.app.core.ui.theme.OceanPrimaryLight
import com.homie.app.core.ui.theme.OceanSecondaryLight
import com.homie.app.feature.coliving.data.HouseholdNote
import com.homie.app.feature.coliving.data.HouseholdPoll
import com.homie.app.feature.coliving.data.ShoppingItem
import com.homie.app.navigation.HomieRoutes

private enum class BoardSectionTab(val label: String) {
    BOARD("Bảng tin"),
    SHOPPING_POLLS("Mua sắm"),
    MEMBERS("Thành viên")
}

private sealed interface PendingBoardDelete {
    data class Rule(val content: String) : PendingBoardDelete
    data class Note(val id: String) : PendingBoardDelete
    data class Shopping(val id: String, val name: String) : PendingBoardDelete
}

@Composable
fun HouseholdBoardScreen(
    onNavigate: (String) -> Unit,
    viewModel: HouseholdBoardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HouseholdBoardContent(
        state = state,
        onNavigate = onNavigate,
        onOpenDialog = viewModel::openDialog,
        onDismissDialog = viewModel::dismissDialog,
        onUpdateInfo = viewModel::updateInfo,
        onAddRule = viewModel::addRule,
        onRemoveRule = viewModel::removeRule,
        onAddNote = viewModel::addNote,
        onDeleteNote = viewModel::deleteNote,
        onAddShoppingItem = viewModel::addShoppingItem,
        onToggleShoppingItem = viewModel::toggleShoppingItem,
        onDeleteShoppingItem = viewModel::deleteShoppingItem,
        onCreatePoll = viewModel::createPoll,
        onVotePoll = viewModel::votePoll,
        onInviteMember = viewModel::inviteMember,
        onLeaveHousehold = viewModel::leaveHousehold,
        onMessageShown = viewModel::onMessageShown,
        onRetry = viewModel::retry
    )
}

@Composable
internal fun HouseholdBoardContent(
    state: HouseholdBoardUiState,
    onNavigate: (String) -> Unit,
    onOpenDialog: (BoardDialog) -> Unit,
    onDismissDialog: () -> Unit,
    onUpdateInfo: (String, String, String, Int) -> Unit,
    onAddRule: (String) -> Unit,
    onRemoveRule: (String) -> Unit,
    onAddNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddShoppingItem: (String, String) -> Unit,
    onToggleShoppingItem: (String) -> Unit,
    onDeleteShoppingItem: (String) -> Unit,
    onCreatePoll: (String, List<String>) -> Unit,
    onVotePoll: (String, Int) -> Unit,
    onInviteMember: (String) -> Unit,
    onLeaveHousehold: () -> Unit,
    onMessageShown: () -> Unit,
    onRetry: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(BoardSectionTab.BOARD) }
    var pendingDelete by remember { mutableStateOf<PendingBoardDelete?>(null) }
    val bottomNavInset = LocalBottomNavInset.current

    HomieScaffold(
        title = "Phòng chung",
        subtitle = state.household?.let { "${state.members.size} thành viên đang ở" },
        userMessage = state.userMessage,
        onMessageShown = onMessageShown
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
                val household = state.household
                val memberById = remember(state.members) { state.members.associateBy { it.uid } }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = bottomNavInset + 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        HouseholdHeroBanner(
                            household = household,
                            members = state.members,
                            onEdit = { onOpenDialog(BoardDialog.EDIT_INFO) }
                        )
                    }

                    item {
                        QuickNavigationRow(onNavigate = onNavigate)
                    }

                    item {
                        HomieSegmentedControl(
                            options = BoardSectionTab.entries.map { it.label },
                            selectedIndex = selectedTab.ordinal,
                            onSelect = { idx -> selectedTab = BoardSectionTab.entries[idx] }
                        )
                    }

                    when (selectedTab) {
                        BoardSectionTab.BOARD -> {
                            item {
                                SectionGlassCard(
                                    title = "Nội quy phòng (${household.pinnedRules.size})",
                                    icon = Icons.Rounded.PushPin,
                                    onAdd = { onOpenDialog(BoardDialog.ADD_RULE) }
                                ) {
                                    if (household.pinnedRules.isEmpty()) {
                                        Text(
                                            text = "Chưa có nội quy ghim nào.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        household.pinnedRules.forEachIndexed { idx, rule ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(HomieTheme.tokens.accentGradient)
                                                )
                                                Text(
                                                    text = rule,
                                                    modifier = Modifier.weight(1f),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                IconButton(onClick = { pendingDelete = PendingBoardDelete.Rule(rule) }) {
                                                    Icon(
                                                        Icons.Rounded.Close,
                                                        contentDescription = "Xoá nội quy",
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (idx < household.pinnedRules.lastIndex) {
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                SectionGlassCard(
                                    title = "Ghi chú phòng (${state.notes.size})",
                                    icon = Icons.Rounded.Description,
                                    onAdd = { onOpenDialog(BoardDialog.ADD_NOTE) }
                                ) {
                                    if (state.notes.isEmpty()) {
                                        Text(
                                            text = "Chưa có ghi chú nào trong phòng.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        state.notes.forEachIndexed { index, note ->
                                            val author = memberById[note.authorId]
                                            val authorName = author?.displayName ?: "Thành viên"
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                HomieAvatar(
                                                    name = authorName,
                                                    photoUrl = author?.avatarUrl,
                                                    size = 34.dp,
                                                    isVerified = author?.verificationStatus == VerificationStatus.VERIFIED
                                                )
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = authorName,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = note.content,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                IconButton(onClick = { pendingDelete = PendingBoardDelete.Note(note.id) }) {
                                                    Icon(
                                                        Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Xoá ghi chú",
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (index < state.notes.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(vertical = 6.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BoardSectionTab.SHOPPING_POLLS -> {
                            item {
                                val remaining = state.shoppingItems.count { !it.isChecked }
                                SectionGlassCard(
                                    title = "Mua sắm chung ($remaining chưa mua)",
                                    icon = Icons.Rounded.ShoppingCart,
                                    onAdd = { onOpenDialog(BoardDialog.ADD_SHOPPING) }
                                ) {
                                    if (state.shoppingItems.isEmpty()) {
                                        Text(
                                            text = "Danh sách mua sắm đang trống.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        state.shoppingItems.forEachIndexed { idx, item ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { onToggleShoppingItem(item.id) }
                                                    .padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = item.isChecked,
                                                    onCheckedChange = { onToggleShoppingItem(item.id) },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = MaterialTheme.colorScheme.primary
                                                    )
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (item.isChecked) FontWeight.Normal else FontWeight.Medium,
                                                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                                                        color = if (item.isChecked) {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                    Text(
                                                        text = "Số lượng: ${item.quantity}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                IconButton(onClick = {
                                                    pendingDelete = PendingBoardDelete.Shopping(item.id, item.name)
                                                }) {
                                                    Icon(
                                                        Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Xoá món đồ",
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (idx < state.shoppingItems.lastIndex) {
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                SectionGlassCard(
                                    title = "Bình chọn nhanh (${state.polls.size})",
                                    icon = Icons.Rounded.Poll,
                                    onAdd = { onOpenDialog(BoardDialog.CREATE_POLL) }
                                ) {
                                    if (state.polls.isEmpty()) {
                                        Text(
                                            text = "Chưa có bình chọn nào.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        state.polls.forEachIndexed { idx, poll ->
                                            PollItem(
                                                poll = poll,
                                                currentUserId = state.currentUserId,
                                                onVote = { optionIndex -> onVotePoll(poll.id, optionIndex) }
                                            )
                                            if (idx < state.polls.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(vertical = 8.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BoardSectionTab.MEMBERS -> {
                            item {
                                HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Thành viên phòng (${state.members.size})",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            HomieGlassPill(
                                                onClick = if (state.invitableUsers.isNotEmpty()) {
                                                    { onOpenDialog(BoardDialog.INVITE_MEMBER) }
                                                } else {
                                                    null
                                                },
                                                elevated = true
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.PersonAdd,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                        tint = if (state.invitableUsers.isNotEmpty()) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                        }
                                                    )
                                                    Text(
                                                        text = "Mời thêm",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (state.invitableUsers.isNotEmpty()) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        state.members.forEachIndexed { idx, member ->
                                            val isMe = member.uid == state.currentUserId
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                HomieAvatar(
                                                    name = member.displayName,
                                                    photoUrl = member.avatarUrl,
                                                    size = 44.dp,
                                                    showGradientRing = isMe,
                                                    isVerified = member.verificationStatus == VerificationStatus.VERIFIED
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = member.displayName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (member.schoolOrCompany.isNotBlank()) {
                                                        Text(
                                                            text = member.schoolOrCompany,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                if (isMe) {
                                                    HomieStatusPill(
                                                        text = "Bạn",
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                            if (idx < state.members.lastIndex) {
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                )
                                            }
                                        }

                                        Spacer(Modifier.height(4.dp))
                                        HomieDestructiveButton(
                                            text = "Rời khỏi phòng chung",
                                            onClick = { onOpenDialog(BoardDialog.CONFIRM_LEAVE) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.ExitToApp,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Rời khỏi phòng chung",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                BoardDialogs(
                    dialog = state.activeDialog,
                    household = household,
                    invitableUsers = state.invitableUsers,
                    onDismiss = onDismissDialog,
                    onUpdateInfo = onUpdateInfo,
                    onAddRule = onAddRule,
                    onAddNote = onAddNote,
                    onAddShoppingItem = onAddShoppingItem,
                    onCreatePoll = onCreatePoll,
                    onInviteMember = onInviteMember,
                    onLeaveHousehold = onLeaveHousehold
                )

                pendingDelete?.let { target ->
                    val (title, message) = when (target) {
                        is PendingBoardDelete.Rule -> "Xoá nội quy?" to "Nội quy \"${target.content}\" sẽ bị gỡ khỏi bảng tin."
                        is PendingBoardDelete.Note -> "Xoá ghi chú?" to "Ghi chú này sẽ bị xoá khỏi phòng chung."
                        is PendingBoardDelete.Shopping -> "Xoá món đồ?" to "Xoá \"${target.name}\" khỏi danh sách mua sắm chung?"
                    }
                    HomieConfirmDialog(
                        title = title,
                        message = message,
                        confirmLabel = "Xoá",
                        isDestructive = true,
                        onConfirm = {
                            when (target) {
                                is PendingBoardDelete.Rule -> onRemoveRule(target.content)
                                is PendingBoardDelete.Note -> onDeleteNote(target.id)
                                is PendingBoardDelete.Shopping -> onDeleteShoppingItem(target.id)
                            }
                            pendingDelete = null
                        },
                        onDismiss = { pendingDelete = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun HouseholdHeroBanner(
    household: Household,
    members: List<User>,
    onEdit: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val daysLeft = daysUntilRentDue(household.rentDueDay)
    val heroBrush = remember(tokens.isDark) {
        Brush.linearGradient(
            colors = listOf(tokens.deckStart, OceanPrimaryLight, OceanSecondaryLight)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(heroBrush)
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = household.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                        Text(
                            text = household.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (household.landlordContact.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Phone,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "Chủ nhà: ${household.landlordContact}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                HomieIconGlassButton(
                    onClick = onEdit,
                    contentDescription = "Sửa thông tin phòng",
                    size = 40.dp,
                    darkOverlay = true
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Overlapping Member Avatar Stack + Rent-due countdown pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MemberAvatarStack(members = members)

                val urgent = daysLeft <= 3
                HomieStatusPill(
                    text = if (daysLeft == 0) {
                        "Đóng tiền hôm nay"
                    } else {
                        "Ngày ${household.rentDueDay} • Còn ${daysLeft}d"
                    },
                    containerColor = if (urgent) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        Color.White.copy(alpha = 0.22f)
                    },
                    contentColor = if (urgent) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        Color.White
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (urgent) MaterialTheme.colorScheme.onErrorContainer else Color.White
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun MemberAvatarStack(members: List<User>) {
    val visible = members.take(4)
    val overflow = (members.size - visible.size).coerceAtLeast(0)
    val count = visible.size + if (overflow > 0) 1 else 0
    val stackWidth = if (count <= 0) 0.dp else ((count - 1) * 22 + 34).dp

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (count > 0) {
            Box(
                modifier = Modifier
                    .width(stackWidth)
                    .height(34.dp)
            ) {
                visible.forEachIndexed { index, user ->
                    Box(
                        modifier = Modifier
                            .offset(x = (index * 22).dp)
                            .size(34.dp)
                            .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                            .clip(CircleShape)
                    ) {
                        HomieAvatar(
                            name = user.displayName,
                            photoUrl = user.avatarUrl,
                            size = 34.dp
                        )
                    }
                }
                if (overflow > 0) {
                    Box(
                        modifier = Modifier
                            .offset(x = (visible.size * 22).dp)
                            .size(34.dp)
                            .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+$overflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = "${members.size} bạn phòng",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.92f)
        )
    }
}

@Composable
private fun QuickNavigationRow(onNavigate: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FeatureGlassTile(
            label = "Chia tiền",
            icon = Icons.Rounded.AccountBalanceWallet,
            iconBg = scheme.primaryContainer,
            iconTint = scheme.onPrimaryContainer,
            onClick = { onNavigate(HomieRoutes.SPLIT_EXPENSES) },
            modifier = Modifier.weight(1f)
        )
        FeatureGlassTile(
            label = "Việc nhà",
            icon = Icons.Rounded.Checklist,
            iconBg = scheme.secondaryContainer,
            iconTint = scheme.onSecondaryContainer,
            onClick = { onNavigate(HomieRoutes.CHORES) },
            modifier = Modifier.weight(1f)
        )
        FeatureGlassTile(
            label = "Thoả thuận",
            icon = Icons.Rounded.Description,
            iconBg = scheme.tertiaryContainer,
            iconTint = scheme.onTertiaryContainer,
            onClick = { onNavigate(HomieRoutes.AGREEMENT) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FeatureGlassTile(
    label: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    HomieGlassCard(
        modifier = modifier,
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        elevated = true,
        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = iconTint
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionGlassCard(
    title: String,
    icon: ImageVector,
    onAdd: () -> Unit,
    content: @Composable () -> Unit
) {
    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                HomieIconGlassButton(
                    onClick = onAdd,
                    contentDescription = "Thêm",
                    size = 36.dp
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun PollItem(
    poll: HouseholdPoll,
    currentUserId: String,
    onVote: (Int) -> Unit
) {
    val tokens = HomieTheme.tokens
    val totalVotes = poll.votesByUser.size.coerceAtLeast(1)
    val myChoice = poll.votesByUser[currentUserId]
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = poll.question,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        poll.options.forEachIndexed { index, option ->
            val votes = poll.votesByUser.values.count { it == index }
            val fraction = if (poll.votesByUser.isEmpty()) 0f else votes.toFloat() / totalVotes
            val isSelected = myChoice == index
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !isSelected) { onVote(index) },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                } else {
                    tokens.glassSurfaceElevated
                },
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else tokens.glassBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "$votes phiếu (${(fraction * 100).toInt()}%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    OceanGradientProgressBar(progress = fraction, height = 7.dp)
                }
            }
        }
    }
}

@Composable
private fun BoardDialogs(
    dialog: BoardDialog?,
    household: Household,
    invitableUsers: List<User>,
    onDismiss: () -> Unit,
    onUpdateInfo: (String, String, String, Int) -> Unit,
    onAddRule: (String) -> Unit,
    onAddNote: (String) -> Unit,
    onAddShoppingItem: (String, String) -> Unit,
    onCreatePoll: (String, List<String>) -> Unit,
    onInviteMember: (String) -> Unit,
    onLeaveHousehold: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val dialogShape = RoundedCornerShape(tokens.sheetCornerRadius)

    when (dialog) {
        BoardDialog.EDIT_INFO -> {
            var name by remember(household) { mutableStateOf(household.name) }
            var address by remember(household) { mutableStateOf(household.address) }
            var landlord by remember(household) { mutableStateOf(household.landlordContact) }
            var dueDay by remember(household) { mutableStateOf(household.rentDueDay.toString()) }
            val parsedDay = dueDay.toIntOrNull()
            val dayInvalid = parsedDay == null || parsedDay !in 1..31
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Sửa thông tin phòng", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomieGlassTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "Tên phòng *",
                            isError = name.isBlank(),
                            singleLine = true
                        )
                        HomieGlassTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = "Địa chỉ *",
                            isError = address.isBlank(),
                            singleLine = false
                        )
                        HomieGlassTextField(
                            value = landlord,
                            onValueChange = { landlord = it },
                            label = "Liên hệ chủ nhà",
                            singleLine = true
                        )
                        HomieGlassTextField(
                            value = dueDay,
                            onValueChange = { dueDay = it.filter(Char::isDigit).take(2) },
                            label = "Ngày đóng tiền (1-31) *",
                            isError = dayInvalid,
                            supportingText = if (dayInvalid) "Nhập ngày từ 1 đến 31" else null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Lưu",
                        enabled = name.isNotBlank() && address.isNotBlank() && !dayInvalid,
                        onClick = { onUpdateInfo(name.trim(), address.trim(), landlord.trim(), parsedDay ?: 1) }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.ADD_RULE -> {
            var text by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Ghim nội quy mới", style = MaterialTheme.typography.titleLarge) },
                text = {
                    HomieGlassTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = "Nội dung nội quy",
                        singleLine = false,
                        minLines = 2
                    )
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Ghim",
                        enabled = text.isNotBlank(),
                        onClick = { onAddRule(text.trim()) }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.ADD_NOTE -> {
            var text by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Đăng ghi chú phòng", style = MaterialTheme.typography.titleLarge) },
                text = {
                    HomieGlassTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = "Nội dung thông báo",
                        singleLine = false,
                        minLines = 3
                    )
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Đăng",
                        enabled = text.isNotBlank(),
                        onClick = { onAddNote(text.trim()) }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.ADD_SHOPPING -> {
            var name by remember { mutableStateOf("") }
            var qty by remember { mutableStateOf("1") }
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Thêm món cần mua", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomieGlassTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "Tên món đồ",
                            singleLine = true
                        )
                        HomieGlassTextField(
                            value = qty,
                            onValueChange = { qty = it },
                            label = "Số lượng",
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Thêm",
                        enabled = name.isNotBlank(),
                        onClick = { onAddShoppingItem(name.trim(), qty.trim()) }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.CREATE_POLL -> {
            var question by remember { mutableStateOf("") }
            var opt1 by remember { mutableStateOf("") }
            var opt2 by remember { mutableStateOf("") }
            var opt3 by remember { mutableStateOf("") }
            val validOpts = listOf(opt1, opt2, opt3).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Tạo bình chọn nhanh", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomieGlassTextField(value = question, onValueChange = { question = it }, label = "Câu hỏi", singleLine = false)
                        HomieGlassTextField(value = opt1, onValueChange = { opt1 = it }, label = "Phương án 1", singleLine = true)
                        HomieGlassTextField(value = opt2, onValueChange = { opt2 = it }, label = "Phương án 2", singleLine = true)
                        HomieGlassTextField(value = opt3, onValueChange = { opt3 = it }, label = "Phương án 3 (tuỳ chọn)", singleLine = true)
                    }
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Tạo",
                        enabled = question.isNotBlank() && validOpts.size >= 2,
                        onClick = { onCreatePoll(question.trim(), validOpts) }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.INVITE_MEMBER -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Mời thành viên vào phòng", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        invitableUsers.forEach { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onInviteMember(user.uid) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HomieAvatar(
                                    name = user.displayName,
                                    photoUrl = user.avatarUrl,
                                    size = 38.dp,
                                    isVerified = user.verificationStatus == VerificationStatus.VERIFIED
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        user.schoolOrCompany,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
            )
        }

        BoardDialog.CONFIRM_LEAVE -> {
            HomieConfirmDialog(
                title = "Rời khỏi phòng chung?",
                message = "Bạn sẽ không còn thấy bảng tin, chi tiêu và lịch việc nhà của phòng này.",
                confirmLabel = "Rời phòng",
                isDestructive = true,
                onConfirm = onLeaveHousehold,
                onDismiss = onDismiss
            )
        }

        null -> Unit
    }
}

@Preview(name = "Board Light", showBackground = true)
@Preview(name = "Board Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HouseholdBoardPreview() {
    val members = FakeDataset.users.take(3)
    HomieTheme {
        HomieAuroraBackground {
            HouseholdBoardContent(
                state = HouseholdBoardUiState(
                    isLoading = false,
                    currentUserId = DEMO_USER_ID,
                    household = Household(
                        id = "h1",
                        name = "Phòng 402 - Chung cư mini Q.5",
                        address = "227 Nguyễn Văn Cừ, Quận 5",
                        landlordContact = "Cô Mai (0909 123 456)",
                        rentDueDay = 5,
                        memberIds = members.map { it.uid },
                        pinnedRules = listOf("Giữ yên tĩnh sau 22:30", "Rửa chén ngay sau khi ăn")
                    ),
                    members = members,
                    notes = listOf(HouseholdNote("n1", "h1", "demo_linh", "Cuối tuần mình về quê nhé.")),
                    shoppingItems = listOf(ShoppingItem("s1", "h1", "Nước rửa chén", "1 chai", false, DEMO_USER_ID)),
                    polls = listOf(HouseholdPoll("p1", "h1", "Tối nay ăn lẩu không?", listOf("Có", "Để mai"), mapOf("demo_linh" to 0)))
                ),
                onNavigate = {},
                onOpenDialog = {},
                onDismissDialog = {},
                onUpdateInfo = { _, _, _, _ -> },
                onAddRule = {},
                onRemoveRule = {},
                onAddNote = {},
                onDeleteNote = {},
                onAddShoppingItem = { _, _ -> },
                onToggleShoppingItem = {},
                onDeleteShoppingItem = {},
                onCreatePoll = { _, _ -> },
                onVotePoll = { _, _ -> },
                onInviteMember = {},
                onLeaveHousehold = {},
                onMessageShown = {},
                onRetry = {}
            )
        }
    }
}
