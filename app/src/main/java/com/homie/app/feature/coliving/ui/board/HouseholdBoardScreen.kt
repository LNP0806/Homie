package com.homie.app.feature.coliving.ui

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.coliving.data.HouseholdNote
import com.homie.app.feature.coliving.data.HouseholdPoll
import com.homie.app.feature.coliving.data.ShoppingItem
import com.homie.app.feature.matching.autopilot.AutopilotTabsHook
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
    AutopilotTabsHook(HomieRoutes.HOUSEHOLD_BOARD, !state.isLoading && state.household != null, selectedTab.name.lowercase()) {
        selectedTab = BoardSectionTab.valueOf(it.uppercase())
    }
    var pendingDelete by remember { mutableStateOf<PendingBoardDelete?>(null) }

    ColivingScaffold(
        title = "Phòng chung",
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
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        HouseholdInfoCard(
                            household = household,
                            memberCount = state.members.size,
                            onEdit = { onOpenDialog(BoardDialog.EDIT_INFO) }
                        )
                    }

                    item {
                        QuickNavigationRow(onNavigate = onNavigate)
                    }

                    item {
                        PrimaryTabRow(
                            selectedTabIndex = selectedTab.ordinal,
                            containerColor = MaterialTheme.colorScheme.background
                        ) {
                            BoardSectionTab.entries.forEach { tab ->
                                val badge = when (tab) {
                                    BoardSectionTab.BOARD -> state.notes.size
                                    BoardSectionTab.SHOPPING_POLLS -> state.shoppingItems.count { !it.isChecked }
                                    BoardSectionTab.MEMBERS -> state.members.size
                                }
                                Tab(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    text = {
                                        Text(
                                            text = if (badge > 0) "${tab.label} ($badge)" else tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }

                    when (selectedTab) {
                        BoardSectionTab.BOARD -> {
                            item {
                                SectionCard(
                                    title = "Nội quy phòng (${household.pinnedRules.size})",
                                    icon = Icons.Default.PushPin,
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
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "• $rule",
                                                    modifier = Modifier.weight(1f),
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                IconButton(onClick = { pendingDelete = PendingBoardDelete.Rule(rule) }) {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = "Xoá nội quy",
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (idx < household.pinnedRules.lastIndex) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                SectionCard(
                                    title = "Ghi chú phòng (${state.notes.size})",
                                    icon = Icons.Default.Description,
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
                                            val authorName = memberById[note.authorId]?.displayName ?: "Thành viên"
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                MemberAvatar(authorName, size = 32)
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = authorName,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = note.content,
                                                        style = MaterialTheme.typography.bodyMedium
                                                    )
                                                }
                                                IconButton(onClick = { pendingDelete = PendingBoardDelete.Note(note.id) }) {
                                                    Icon(
                                                        Icons.Default.DeleteOutline,
                                                        contentDescription = "Xoá ghi chú",
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (index < state.notes.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(vertical = 6.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant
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
                                SectionCard(
                                    title = "Mua sắm chung ($remaining chưa mua)",
                                    icon = Icons.Default.ShoppingCart,
                                    onAdd = { onOpenDialog(BoardDialog.ADD_SHOPPING) }
                                ) {
                                    if (state.shoppingItems.isEmpty()) {
                                        Text(
                                            text = "Danh sách mua sắm đang trống.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        state.shoppingItems.forEach { item ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = item.isChecked,
                                                    onCheckedChange = { onToggleShoppingItem(item.id) }
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.name,
                                                        style = MaterialTheme.typography.bodyMedium,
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
                                                        Icons.Default.DeleteOutline,
                                                        contentDescription = "Xoá món đồ",
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                SectionCard(
                                    title = "Bình chọn nhanh (${state.polls.size})",
                                    icon = Icons.Default.Poll,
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
                                                    color = MaterialTheme.colorScheme.outlineVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BoardSectionTab.MEMBERS -> {
                            item {
                                OutlinedCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = ColivingCardShape,
                                    colors = CardDefaults.outlinedCardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Thành viên phòng (${state.members.size})",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            TextButton(
                                                onClick = { onOpenDialog(BoardDialog.INVITE_MEMBER) },
                                                enabled = state.invitableUsers.isNotEmpty()
                                            ) {
                                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Mời thêm")
                                            }
                                        }

                                        state.members.forEachIndexed { idx, member ->
                                            val isMe = member.uid == state.currentUserId
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                MemberAvatar(member.displayName, size = 40)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = member.displayName,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        fontWeight = FontWeight.Medium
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
                                                    StatusPill(
                                                        text = "Bạn",
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                            if (idx < state.members.lastIndex) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            }
                                        }

                                        Spacer(Modifier.height(4.dp))
                                        OutlinedButton(
                                            onClick = { onOpenDialog(BoardDialog.CONFIRM_LEAVE) },
                                            modifier = Modifier.fillMaxWidth(),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            )
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.ExitToApp,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Rời khỏi phòng chung")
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
                    ColivingConfirmDialog(
                        title = title,
                        message = message,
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
private fun HouseholdInfoCard(
    household: Household,
    memberCount: Int,
    onEdit: () -> Unit
) {
    val daysLeft = daysUntilRentDue(household.rentDueDay)
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ColivingCardShape,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = household.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$memberCount thành viên đang ở",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Sửa thông tin phòng",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = household.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (household.landlordContact.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Chủ nhà: ${household.landlordContact}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            StatusPill(
                text = if (daysLeft == 0) {
                    "Hôm nay đến hạn đóng tiền phòng (ngày ${household.rentDueDay})"
                } else {
                    "Đóng tiền ngày ${household.rentDueDay} • Còn $daysLeft ngày"
                },
                containerColor = if (daysLeft <= 3) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (daysLeft <= 3) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                }
            )
        }
    }
}

@Composable
private fun QuickNavigationRow(onNavigate: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FeatureTile(
            label = "Thoả thuận",
            icon = Icons.Default.Description,
            iconBg = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = { onNavigate(HomieRoutes.AGREEMENT) },
            modifier = Modifier.weight(1f)
        )
        FeatureTile(
            label = "Chi tiêu",
            icon = Icons.Default.AccountBalanceWallet,
            iconBg = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            onClick = { onNavigate(HomieRoutes.SPLIT_EXPENSES) },
            modifier = Modifier.weight(1f)
        )
        FeatureTile(
            label = "Việc nhà",
            icon = Icons.Default.Checklist,
            iconBg = MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
            onClick = { onNavigate(HomieRoutes.CHORES) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FeatureTile(
    label: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        shape = ColivingCardShape,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = iconTint)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    onAdd: () -> Unit,
    content: @Composable () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ColivingCardShape,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onAdd) {
                    Icon(Icons.Default.Add, contentDescription = "Thêm")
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
    val totalVotes = poll.votesByUser.size.coerceAtLeast(1)
    val myChoice = poll.votesByUser[currentUserId]
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = poll.question,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
        poll.options.forEachIndexed { index, option ->
            val votes = poll.votesByUser.values.count { it == index }
            val fraction = if (poll.votesByUser.isEmpty()) 0f else votes.toFloat() / totalVotes
            val isSelected = myChoice == index
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !isSelected) { onVote(index) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                }
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isSelected) "✓ $option" else option,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$votes phiếu",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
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
                title = { Text("Sửa thông tin phòng") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Tên phòng *") },
                            singleLine = true,
                            isError = name.isBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Địa chỉ *") },
                            isError = address.isBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = landlord,
                            onValueChange = { landlord = it },
                            label = { Text("Liên hệ chủ nhà") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = dueDay,
                            onValueChange = { dueDay = it.filter(Char::isDigit).take(2) },
                            label = { Text("Ngày đóng tiền (1-31) *") },
                            singleLine = true,
                            isError = dayInvalid,
                            supportingText = if (dayInvalid) {
                                { Text("Nhập ngày từ 1 đến 31") }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = name.isNotBlank() && address.isNotBlank() && !dayInvalid,
                        onClick = { onUpdateInfo(name.trim(), address.trim(), landlord.trim(), parsedDay ?: 1) }
                    ) {
                        Text("Lưu")
                    }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.ADD_RULE -> {
            var text by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ghim nội quy mới") },
                text = {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Nội dung nội quy") },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(enabled = text.isNotBlank(), onClick = { onAddRule(text.trim()) }) { Text("Ghim") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.ADD_NOTE -> {
            var text by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Đăng ghi chú phòng") },
                text = {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Nội dung thông báo") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(enabled = text.isNotBlank(), onClick = { onAddNote(text.trim()) }) { Text("Đăng") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.ADD_SHOPPING -> {
            var name by remember { mutableStateOf("") }
            var qty by remember { mutableStateOf("1") }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Thêm món cần mua") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Tên món đồ") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = qty,
                            onValueChange = { qty = it },
                            label = { Text("Số lượng") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(enabled = name.isNotBlank(), onClick = { onAddShoppingItem(name.trim(), qty.trim()) }) {
                        Text("Thêm")
                    }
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
                title = { Text("Tạo bình chọn nhanh") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("Câu hỏi") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text("Phương án 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text("Phương án 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text("Phương án 3 (tuỳ chọn)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {
                    Button(
                        enabled = question.isNotBlank() && validOpts.size >= 2,
                        onClick = { onCreatePoll(question.trim(), validOpts) }
                    ) {
                        Text("Tạo")
                    }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.INVITE_MEMBER -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Mời thành viên vào phòng") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        invitableUsers.forEach { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onInviteMember(user.uid) }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MemberAvatar(user.displayName, size = 36)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(user.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(user.schoolOrCompany, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
            )
        }

        BoardDialog.CONFIRM_LEAVE -> {
            ColivingConfirmDialog(
                title = "Rời khỏi phòng chung?",
                message = "Bạn sẽ không còn thấy bảng tin, chi tiêu và lịch việc nhà của phòng này.",
                confirmLabel = "Rời phòng",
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
