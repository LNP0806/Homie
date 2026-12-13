package com.homie.app.feature.coliving.ui

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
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
import com.homie.app.navigation.HomieRoutes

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

@OptIn(ExperimentalLayoutApi::class)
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
    ColivingScaffold(
        title = "Phòng chung",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            IconButton(onClick = { onNavigate(HomieRoutes.ADMIN_DASHBOARD) }) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin Dashboard")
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
                val household = state.household
                val memberById = remember(state.members) { state.members.associateBy { it.uid } }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Household Info Card
                    item {
                        HouseholdInfoCard(
                            household = household,
                            onEdit = { onOpenDialog(BoardDialog.EDIT_INFO) }
                        )
                    }

                    // 2. Quick Actions to other Co-living & Admin screens
                    item {
                        QuickNavigationRow(onNavigate = onNavigate)
                    }

                    // 3. Pinned Rules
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
                                household.pinnedRules.forEach { rule ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "• $rule",
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        IconButton(onClick = { onRemoveRule(rule) }) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Xoá nội quy",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Household Notes
                    item {
                        SectionCard(
                            title = "Bảng tin & Ghi chú (${state.notes.size})",
                            icon = Icons.Default.Description,
                            onAdd = { onOpenDialog(BoardDialog.ADD_NOTE) }
                        ) {
                            if (state.notes.isEmpty()) {
                                Text(
                                    text = "Chưa có thông báo nào trong phòng.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                state.notes.forEachIndexed { index, note ->
                                    val authorName = memberById[note.authorId]?.displayName ?: "Thành viên"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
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
                                        IconButton(onClick = { onDeleteNote(note.id) }) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Xoá ghi chú",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (index < state.notes.lastIndex) {
                                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                    }
                                }
                            }
                        }
                    }

                    // 5. Shared Shopping List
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
                                        IconButton(onClick = { onDeleteShoppingItem(item.id) }) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Xoá món đồ",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Quick Polls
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
                                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                                    }
                                }
                            }
                        }
                    }

                    // 7. Members Management
                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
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
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.members.forEach { member ->
                                        AssistChip(
                                            onClick = {},
                                            label = { Text(member.displayName) },
                                            leadingIcon = { MemberAvatar(member.displayName, size = 24) }
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { onOpenDialog(BoardDialog.CONFIRM_LEAVE) }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ExitToApp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Rời khỏi phòng chung", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // Dialogs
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
            }
        }
    }
}

@Composable
private fun HouseholdInfoCard(
    household: Household,
    onEdit: () -> Unit
) {
    val daysLeft = daysUntilRentDue(household.rentDueDay)
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = household.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Sửa thông tin phòng",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = household.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            if (household.landlordContact.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Chủ nhà: ${household.landlordContact}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            StatusPill(
                text = if (daysLeft == 0) {
                    "Hôm nay đến hạn đóng tiền phòng (ngày ${household.rentDueDay})"
                } else {
                    "Đóng tiền ngày ${household.rentDueDay} • Còn $daysLeft ngày"
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun QuickNavigationRow(onNavigate: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(
            onClick = { onNavigate(HomieRoutes.AGREEMENT) },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(4.dp))
                Text("Thoả thuận", style = MaterialTheme.typography.labelMedium)
            }
        }
        FilledTonalButton(
            onClick = { onNavigate(HomieRoutes.SPLIT_EXPENSES) },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(4.dp))
                Text("Chi tiêu", style = MaterialTheme.typography.labelMedium)
            }
        }
        FilledTonalButton(
            onClick = { onNavigate(HomieRoutes.CHORES) },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(4.dp))
                Text("Việc nhà", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onAdd: () -> Unit,
    content: @Composable () -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = poll.question,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
        poll.options.forEachIndexed { index, option ->
            val votes = poll.votesByUser.values.count { it == index }
            val fraction = if (poll.votesByUser.isEmpty()) 0f else votes.toFloat() / totalVotes
            val isSelected = myChoice == index
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onVote(index) },
                shape = MaterialTheme.shapes.small,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                }
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isSelected) "✓ $option" else option,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Text(
                            text = "$votes phiếu",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth()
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
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Sửa thông tin phòng") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên phòng") })
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Địa chỉ") })
                        OutlinedTextField(value = landlord, onValueChange = { landlord = it }, label = { Text("Liên hệ chủ nhà") })
                        OutlinedTextField(
                            value = dueDay,
                            onValueChange = { dueDay = it.filter(Char::isDigit) },
                            label = { Text("Ngày đóng tiền (1-31)") }
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = { onUpdateInfo(name, address, landlord, dueDay.toIntOrNull() ?: 5) }) {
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
                confirmButton = { Button(onClick = { onAddRule(text) }) { Text("Ghim") } },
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
                confirmButton = { Button(onClick = { onAddNote(text) }) { Text("Đăng") } },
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên món đồ") })
                        OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Số lượng") })
                    }
                },
                confirmButton = { Button(onClick = { onAddShoppingItem(name, qty) }) { Text("Thêm") } },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        BoardDialog.CREATE_POLL -> {
            var question by remember { mutableStateOf("") }
            var opt1 by remember { mutableStateOf("") }
            var opt2 by remember { mutableStateOf("") }
            var opt3 by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Tạo bình chọn nhanh") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("Câu hỏi") })
                        OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text("Phương án 1") })
                        OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text("Phương án 2") })
                        OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text("Phương án 3 (tuỳ chọn)") })
                    }
                },
                confirmButton = {
                    Button(onClick = { onCreatePoll(question, listOf(opt1, opt2, opt3)) }) {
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        invitableUsers.forEach { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onInviteMember(user.uid) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MemberAvatar(user.displayName, size = 32)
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
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Rời khỏi phòng chung?") },
                text = { Text("Bạn sẽ không còn thấy bảng tin, chi tiêu và lịch việc nhà của phòng này.") },
                confirmButton = {
                    Button(onClick = onLeaveHousehold) { Text("Rời phòng") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Ở lại") } }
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
                    name = "Phòng 402 – Chung cư mini Q.5",
                    address = "227 Nguyễn Văn Cừ, Quận 5",
                    landlordContact = "Cô Mai – 0909 123 456",
                    rentDueDay = 5,
                    memberIds = members.map { it.uid },
                    pinnedRules = listOf("Giữ yên tĩnh sau 22:30", "Rửa chén ngay sau khi ăn")
                ),
                members = members,
                notes = listOf(HouseholdNote("n1", "h1", "demo_linh", "Cuối tuần mình về quê nhé!")),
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
