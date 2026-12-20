package com.homie.app.feature.coliving.ui

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Household
import com.homie.app.core.model.SharedExpense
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
import com.homie.app.feature.coliving.data.ExpenseCategory
import com.homie.app.feature.coliving.data.SplitType
import com.homie.app.feature.coliving.domain.DebtTransfer

private enum class ExpensesTab(val label: String) {
    LIST("Khoản chi"),
    SUMMARY("Công nợ & Thống kê")
}

@Composable
fun SplitExpensesScreen(
    onBack: () -> Unit,
    viewModel: SplitExpensesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SplitExpensesContent(
        state = state,
        onBack = onBack,
        onSelectCategory = viewModel::selectCategory,
        onOpenAddDialog = viewModel::openAddDialog,
        onDismissAddDialog = viewModel::dismissAddDialog,
        onAddExpense = viewModel::addExpense,
        onDeleteExpense = viewModel::deleteExpense,
        onMarkDebtSettled = viewModel::markDebtSettled,
        onSendRentReminder = viewModel::sendRentReminder,
        onMessageShown = viewModel::onMessageShown,
        onRetry = viewModel::retry
    )
}

@Composable
internal fun SplitExpensesContent(
    state: SplitExpensesUiState,
    onBack: () -> Unit,
    onSelectCategory: (String?) -> Unit,
    onOpenAddDialog: () -> Unit,
    onDismissAddDialog: () -> Unit,
    onAddExpense: (String, String, Long, String, String, Map<String, Double>, Map<String, Long>, String?) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onMarkDebtSettled: (DebtTransfer) -> Unit,
    onSendRentReminder: () -> Unit,
    onMessageShown: () -> Unit,
    onRetry: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(ExpensesTab.LIST) }
    var deletingExpense by remember { mutableStateOf<SharedExpense?>(null) }
    var settlingTransfer by remember { mutableStateOf<DebtTransfer?>(null) }
    val tokens = HomieTheme.tokens

    HomieScaffold(
        title = "Chi tiêu chung",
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
                        .clickable(onClick = onOpenAddDialog),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Thêm khoản chi",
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
                val daysLeft = daysUntilRentDue(state.household.rentDueDay)
                val youOweVnd = remember(state.debtTransfers, state.currentUserId) {
                    state.debtTransfers.filter { it.fromUserId == state.currentUserId }.sumOf { it.amountVnd }
                }
                val owedToYouVnd = remember(state.debtTransfers, state.currentUserId) {
                    state.debtTransfers.filter { it.toUserId == state.currentUserId }.sumOf { it.amountVnd }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    // Ocean Breeze Balance Summary Hero Glass Card
                    BalanceSummaryHeroCard(
                        totalSpentVnd = state.totalSpentVnd,
                        youOweVnd = youOweVnd,
                        owedToYouVnd = owedToYouVnd,
                        rentDueDay = state.household.rentDueDay,
                        daysLeft = daysLeft,
                        onSendRentReminder = onSendRentReminder,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    val debtSuffix = if (state.debtTransfers.isNotEmpty()) " (${state.debtTransfers.size})" else ""
                    HomieSegmentedControl(
                        options = listOf(
                            "Khoản chi (${state.expenses.size})",
                            "Công nợ$debtSuffix"
                        ),
                        selectedIndex = selectedTab.ordinal,
                        onSelect = { idx -> selectedTab = ExpensesTab.entries[idx] },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )

                    when (selectedTab) {
                        ExpensesTab.LIST -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item {
                                            HomieFilterChip(
                                                label = "Tất cả (${state.expenses.size})",
                                                selected = state.selectedCategory == null,
                                                onClick = { onSelectCategory(null) }
                                            )
                                        }
                                        items(ExpenseCategory.all) { cat ->
                                            HomieFilterChip(
                                                label = expenseCategoryLabel(cat),
                                                selected = state.selectedCategory == cat,
                                                onClick = { onSelectCategory(cat) }
                                            )
                                        }
                                    }
                                }

                                if (state.debtTransfers.isNotEmpty()) {
                                    val priorityDebt = state.debtTransfers.firstOrNull {
                                        it.fromUserId == state.currentUserId || it.toUserId == state.currentUserId
                                    } ?: state.debtTransfers.first()
                                    val fromName = memberById[priorityDebt.fromUserId]?.displayName ?: priorityDebt.fromUserId
                                    val toName = memberById[priorityDebt.toUserId]?.displayName ?: priorityDebt.toUserId
                                    item(key = "quick_settle") {
                                        QuickSettleBanner(
                                            fromName = fromName,
                                            toName = toName,
                                            transfer = priorityDebt,
                                            onSettle = { settlingTransfer = priorityDebt }
                                        )
                                    }
                                }

                                if (state.filteredExpenses.isEmpty()) {
                                    item {
                                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = "Chưa có khoản chi nào trong mục này.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    items(state.filteredExpenses, key = { it.id }) { expense ->
                                        val payerName = memberById[expense.paidByUserId]?.displayName ?: "Thành viên"
                                        ExpenseLedgerCard(
                                            expense = expense,
                                            payerName = payerName,
                                            onDelete = { deletingExpense = expense }
                                        )
                                    }
                                }
                            }
                        }

                        ExpensesTab.SUMMARY -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item {
                                    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(
                                                text = "Bảng công nợ (Ai nợ ai)",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (state.debtTransfers.isEmpty()) {
                                                Text(
                                                    text = "Tất cả khoản chi đã được thanh toán sòng phẳng!",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = tokens.success
                                                )
                                            } else {
                                                state.debtTransfers.forEachIndexed { idx, transfer ->
                                                    val fromUser = memberById[transfer.fromUserId]
                                                    val toUser = memberById[transfer.toUserId]
                                                    val fromName = fromUser?.displayName ?: transfer.fromUserId
                                                    val toName = toUser?.displayName ?: transfer.toUserId
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        HomieAvatar(
                                                            name = fromName,
                                                            photoUrl = fromUser?.avatarUrl,
                                                            size = 38.dp,
                                                            isVerified = fromUser?.verificationStatus == VerificationStatus.VERIFIED
                                                        )
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = "$fromName → $toName",
                                                                style = MaterialTheme.typography.titleSmall,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = formatVnd(transfer.amountVnd),
                                                                style = MaterialTheme.typography.titleMedium.copy(
                                                                    fontFeatureSettings = "tnum"
                                                                ),
                                                                color = MaterialTheme.colorScheme.error,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                        SettlePillButton(onClick = { settlingTransfer = transfer })
                                                    }
                                                    if (idx < state.debtTransfers.lastIndex) {
                                                        HorizontalDivider(
                                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    ExpenseChartsCard(
                                        monthlyTotals = state.monthlyTotals,
                                        categoryTotals = state.categoryTotals,
                                        totalSpentVnd = state.totalSpentVnd
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.showAddDialog) {
                    AddExpenseDialog(
                        members = state.members,
                        defaultPayerId = state.currentUserId,
                        onDismiss = onDismissAddDialog,
                        onConfirm = onAddExpense
                    )
                }

                deletingExpense?.let { exp ->
                    HomieConfirmDialog(
                        title = "Xoá khoản chi?",
                        message = "Xoá \"${exp.title}\" (${formatVnd(exp.amountVnd)})? Công nợ phòng sẽ được tính lại.",
                        confirmLabel = "Xoá",
                        isDestructive = true,
                        onConfirm = {
                            onDeleteExpense(exp.id)
                            deletingExpense = null
                        },
                        onDismiss = { deletingExpense = null }
                    )
                }

                settlingTransfer?.let { transfer ->
                    val fromName = memberById[transfer.fromUserId]?.displayName ?: transfer.fromUserId
                    val toName = memberById[transfer.toUserId]?.displayName ?: transfer.toUserId
                    HomieConfirmDialog(
                        title = "Xác nhận đã thanh toán?",
                        message = "$fromName đã trả $toName số tiền ${formatVnd(transfer.amountVnd)}?",
                        confirmLabel = "Xác nhận",
                        isDestructive = false,
                        onConfirm = {
                            onMarkDebtSettled(transfer)
                            settlingTransfer = null
                        },
                        onDismiss = { settlingTransfer = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun BalanceSummaryHeroCard(
    totalSpentVnd: Long,
    youOweVnd: Long,
    owedToYouVnd: Long,
    rentDueDay: Int,
    daysLeft: Int,
    onSendRentReminder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = HomieTheme.tokens
    val scheme = MaterialTheme.colorScheme

    HomieGlassCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Tổng chi tiêu phòng",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant
                    )
                    Text(
                        text = formatVnd(totalSpentVnd),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        color = scheme.primary
                    )
                }
                HomieGlassPill(
                    onClick = onSendRentReminder,
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = scheme.secondary
                        )
                        Text(
                            text = "Nhắc phòng",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BalanceStatPill(
                    label = "Bạn cần trả",
                    amountVnd = youOweVnd,
                    icon = Icons.Rounded.ArrowUpward,
                    accentColor = if (youOweVnd > 0L) scheme.error else scheme.onSurfaceVariant,
                    bgColor = if (youOweVnd > 0L) scheme.errorContainer.copy(alpha = 0.55f) else scheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f)
                )
                BalanceStatPill(
                    label = "Bạn sẽ nhận",
                    amountVnd = owedToYouVnd,
                    icon = Icons.Rounded.ArrowDownward,
                    accentColor = if (owedToYouVnd > 0L) tokens.success else scheme.onSurfaceVariant,
                    bgColor = if (owedToYouVnd > 0L) tokens.successContainer.copy(alpha = 0.65f) else scheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = if (daysLeft == 0) {
                    "Hôm nay đến hạn đóng tiền phòng (ngày $rentDueDay)"
                } else {
                    "Hạn đóng tiền phòng ngày $rentDueDay • Còn $daysLeft ngày"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (daysLeft <= 3) scheme.error else scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BalanceStatPill(
    label: String,
    amountVnd: Long,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = bgColor
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = accentColor)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatVnd(amountVnd),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickSettleBanner(
    fromName: String,
    toName: String,
    transfer: DebtTransfer,
    onSettle: () -> Unit
) {
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        shape = RoundedCornerShape(18.dp),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Thanh toán nhanh",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$fromName → $toName • ${formatVnd(transfer.amountVnd)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SettlePillButton(onClick = onSettle)
        }
    }
}

@Composable
private fun SettlePillButton(onClick: () -> Unit) {
    val tokens = HomieTheme.tokens
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(tokens.accentGradient)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Đã trả",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ExpenseLedgerCard(
    expense: SharedExpense,
    payerName: String,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val splitLabel = when (expense.splitType) {
        SplitType.RATIO -> "Theo tỉ lệ"
        SplitType.CUSTOM -> "Tuỳ chỉnh"
        else -> "Chia đều"
    }
    val (badgeBg, badgeTint) = when (expense.category) {
        ExpenseCategory.RENT -> scheme.primaryContainer to scheme.onPrimaryContainer
        ExpenseCategory.ELECTRICITY -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        ExpenseCategory.WATER -> scheme.secondaryContainer to scheme.onSecondaryContainer
        else -> scheme.surfaceVariant to scheme.onSurfaceVariant
    }

    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = expenseCategoryIcon(expense.category),
                    contentDescription = expenseCategoryLabel(expense.category),
                    tint = badgeTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = expense.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${expenseCategoryLabel(expense.category)} • $splitLabel • $payerName",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!expense.receiptImageUrl.isNullOrBlank()) {
                    HomieStatusPill(
                        text = "Có hoá đơn",
                        containerColor = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer,
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = scheme.onSecondaryContainer
                            )
                        }
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatVnd(expense.amountVnd),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Xoá khoản chi",
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AddExpenseDialog(
    members: List<User>,
    defaultPayerId: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long, String, String, Map<String, Double>, Map<String, Long>, String?) -> Unit
) {
    val tokens = HomieTheme.tokens
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.SUPPLIES) }
    var payerId by remember { mutableStateOf(defaultPayerId.ifEmpty { members.firstOrNull()?.uid.orEmpty() }) }
    var splitType by remember { mutableStateOf(SplitType.EQUAL) }
    var receiptUri by remember { mutableStateOf<String?>(null) }

    val ratios = remember(members) {
        mutableStateMapOf<String, String>().apply {
            members.forEach { put(it.uid, "1") }
        }
    }
    val customAmounts = remember(members) {
        mutableStateMapOf<String, String>().apply {
            members.forEach { put(it.uid, "0") }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) receiptUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.sheetCornerRadius),
        containerColor = tokens.glassSurfaceElevated,
        title = { Text("Thêm khoản chi mới", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomieGlassTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Tên khoản chi",
                    singleLine = true
                )
                HomieGlassTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = "Số tiền (VNĐ)",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Text("Danh mục", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExpenseCategory.all) { cat ->
                        HomieFilterChip(
                            label = expenseCategoryLabel(cat),
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }

                Text("Người đã thanh toán", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(members, key = { it.uid }) { member ->
                        HomieFilterChip(
                            label = member.displayName,
                            selected = payerId == member.uid,
                            onClick = { payerId = member.uid }
                        )
                    }
                }

                Text("Cách chia tiền", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        SplitType.EQUAL to "Chia đều",
                        SplitType.RATIO to "Tỉ lệ",
                        SplitType.CUSTOM to "Tuỳ chỉnh"
                    ).forEach { (type, label) ->
                        HomieFilterChip(
                            label = label,
                            selected = splitType == type,
                            onClick = { splitType = type }
                        )
                    }
                }

                if (splitType == SplitType.RATIO) {
                    members.forEach { m ->
                        HomieGlassTextField(
                            value = ratios[m.uid].orEmpty(),
                            onValueChange = { raw ->
                                val filtered = buildString {
                                    var hasDot = false
                                    raw.forEach { ch ->
                                        when {
                                            ch.isDigit() -> append(ch)
                                            (ch == '.' || ch == ',') && !hasDot && isNotEmpty() -> {
                                                hasDot = true
                                                append('.')
                                            }
                                        }
                                    }
                                }.take(8)
                                ratios[m.uid] = filtered
                            },
                            label = "Tỉ lệ của ${m.displayName}",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                } else if (splitType == SplitType.CUSTOM) {
                    val totalAmount = amountText.toLongOrNull() ?: 0L
                    val enteredSum = members.sumOf { customAmounts[it.uid]?.toLongOrNull() ?: 0L }
                    val remaining = totalAmount - enteredSum
                    val statusText = when {
                        totalAmount <= 0L -> "Nhập tổng số tiền ở trên trước"
                        remaining == 0L -> "Khớp tổng tiền (${formatVnd(totalAmount)}) ✓"
                        remaining > 0L -> "Còn thiếu: ${formatVnd(remaining)}"
                        else -> "Vượt quá tổng tiền: ${formatVnd(-remaining)}"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (totalAmount > 0L && remaining == 0L) {
                            tokens.success
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    members.forEach { m ->
                        HomieGlassTextField(
                            value = customAmounts[m.uid].orEmpty(),
                            onValueChange = { customAmounts[m.uid] = it.filter(Char::isDigit).take(12) },
                            label = "Số tiền của ${m.displayName} (VNĐ)",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
                HomieGlassButton(
                    text = if (receiptUri == null) "Đính kèm ảnh hoá đơn" else "Đã chọn ảnh hoá đơn ✓",
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
            }
        },
        confirmButton = {
            val amount = amountText.toLongOrNull() ?: 0L
            val ratioSum = members.sumOf { ratios[it.uid]?.toDoubleOrNull() ?: 0.0 }
            val customSum = members.sumOf { customAmounts[it.uid]?.toLongOrNull() ?: 0L }
            val splitValid = when (splitType) {
                SplitType.RATIO -> ratioSum > 0.0
                SplitType.CUSTOM -> amount > 0L && customSum == amount
                else -> true
            }
            val canSave = title.isNotBlank() && amount > 0L && payerId.isNotBlank() && splitValid
            HomieGradientButton(
                text = "Lưu",
                enabled = canSave,
                onClick = {
                    val ratioMap = members.associate { it.uid to (ratios[it.uid]?.toDoubleOrNull() ?: 0.0) }
                    val customMap = members.associate { it.uid to (customAmounts[it.uid]?.toLongOrNull() ?: 0L) }
                    onConfirm(title.trim(), category, amount, payerId, splitType, ratioMap, customMap, receiptUri)
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
    )
}

@Preview(name = "Expenses Light", showBackground = true)
@Preview(name = "Expenses Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SplitExpensesPreview() {
    val members = FakeDataset.users.take(3)
    HomieTheme {
        HomieAuroraBackground {
            SplitExpensesContent(
                state = SplitExpensesUiState(
                    isLoading = false,
                    currentUserId = DEMO_USER_ID,
                    household = Household(id = "h1", name = "Phòng 402", rentDueDay = 5, memberIds = members.map { it.uid }),
                    members = members,
                    debtTransfers = listOf(DebtTransfer("demo_linh", DEMO_USER_ID, 850_000L)),
                    monthlyTotals = listOf(MonthlyExpenseTotal("T11/26", 8_200_000L), MonthlyExpenseTotal("T12/26", 8_550_000L)),
                    categoryTotals = listOf(CategoryExpenseTotal(ExpenseCategory.RENT, 7_500_000L)),
                    totalSpentVnd = 8_550_000L
                ),
                onBack = {},
                onSelectCategory = {},
                onOpenAddDialog = {},
                onDismissAddDialog = {},
                onAddExpense = { _, _, _, _, _, _, _, _ -> },
                onDeleteExpense = {},
                onMarkDebtSettled = {},
                onSendRentReminder = {},
                onMessageShown = {},
                onRetry = {}
            )
        }
    }
}
