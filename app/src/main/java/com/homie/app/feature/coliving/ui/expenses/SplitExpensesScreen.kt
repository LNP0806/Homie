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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Receipt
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
import androidx.compose.runtime.mutableStateMapOf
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
import com.homie.app.core.model.Household
import com.homie.app.core.model.SharedExpense
import com.homie.app.core.model.User
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.coliving.data.ExpenseCategory
import com.homie.app.feature.coliving.data.SplitType
import com.homie.app.feature.coliving.domain.DebtTransfer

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
    ColivingScaffold(
        title = "Chi tiêu chung",
        onBack = onBack,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        floatingActionButton = {
            if (state.household != null) {
                FloatingActionButton(onClick = onOpenAddDialog) {
                    Icon(Icons.Default.Add, contentDescription = "Thêm khoản chi")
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

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Rent due reminder banner
                    item {
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Nhắc hạn đóng tiền phòng",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "Ngày ${state.household.rentDueDay} hàng tháng (còn $daysLeft ngày)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                TextButton(onClick = onSendRentReminder) {
                                    Text("Nhắc phòng")
                                }
                            }
                        }
                    }

                    // Who owes whom card
                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Bảng công nợ (Ai nợ ai)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (state.debtTransfers.isEmpty()) {
                                    Text(
                                        text = "Tuyệt vời! Hiện không có khoản nợ nào giữa các thành viên.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    state.debtTransfers.forEach { transfer ->
                                        val fromName = memberById[transfer.fromUserId]?.displayName ?: transfer.fromUserId
                                        val toName = memberById[transfer.toUserId]?.displayName ?: transfer.toUserId
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "$fromName → $toName",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = formatVnd(transfer.amountVnd),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            OutlinedButton(onClick = { onMarkDebtSettled(transfer) }) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Đã trả")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Charts
                    item {
                        ExpenseChartsCard(
                            monthlyTotals = state.monthlyTotals,
                            categoryTotals = state.categoryTotals,
                            totalSpentVnd = state.totalSpentVnd
                        )
                    }

                    // Category filter chips
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = state.selectedCategory == null,
                                    onClick = { onSelectCategory(null) },
                                    label = { Text("Tất cả (${state.expenses.size})") }
                                )
                            }
                            items(ExpenseCategory.all) { cat ->
                                FilterChip(
                                    selected = state.selectedCategory == cat,
                                    onClick = { onSelectCategory(cat) },
                                    label = { Text(expenseCategoryLabel(cat)) }
                                )
                            }
                        }
                    }

                    // Expense items
                    if (state.filteredExpenses.isEmpty()) {
                        item {
                            Text(
                                text = "Chưa có khoản chi nào trong mục này.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(state.filteredExpenses, key = { it.id }) { expense ->
                            val payerName = memberById[expense.paidByUserId]?.displayName ?: "Thành viên"
                            ExpenseRowCard(
                                expense = expense,
                                payerName = payerName,
                                onDelete = { onDeleteExpense(expense.id) }
                            )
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
            }
        }
    }
}

@Composable
private fun ExpenseRowCard(
    expense: SharedExpense,
    payerName: String,
    onDelete: () -> Unit
) {
    val splitLabel = when (expense.splitType) {
        SplitType.RATIO -> "Theo tỉ lệ"
        SplitType.CUSTOM -> "Tuỳ chỉnh"
        else -> "Chia đều"
    }
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = expense.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${expenseCategoryLabel(expense.category)} • $splitLabel • Trả bởi $payerName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!expense.receiptImageUrl.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Receipt,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Có đính kèm ảnh hoá đơn",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Text(
                text = formatVnd(expense.amountVnd),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Xoá khoản chi", modifier = Modifier.size(18.dp))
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
        title = { Text("Thêm khoản chi mới") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tên khoản chi") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Số tiền (VNĐ)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Danh mục", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExpenseCategory.all) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(expenseCategoryLabel(cat)) }
                        )
                    }
                }

                Text("Người đã thanh toán", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(members, key = { it.uid }) { member ->
                        FilterChip(
                            selected = payerId == member.uid,
                            onClick = { payerId = member.uid },
                            label = { Text(member.displayName) }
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
                        FilterChip(
                            selected = splitType == type,
                            onClick = { splitType = type },
                            label = { Text(label) }
                        )
                    }
                }

                if (splitType == SplitType.RATIO) {
                    members.forEach { m ->
                        OutlinedTextField(
                            value = ratios[m.uid].orEmpty(),
                            onValueChange = { ratios[m.uid] = it },
                            label = { Text("Tỉ lệ của ${m.displayName}") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else if (splitType == SplitType.CUSTOM) {
                    members.forEach { m ->
                        OutlinedTextField(
                            value = customAmounts[m.uid].orEmpty(),
                            onValueChange = { customAmounts[m.uid] = it.filter(Char::isDigit) },
                            label = { Text("Số tiền của ${m.displayName} (VNĐ)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (receiptUri == null) "Đính kèm ảnh hoá đơn" else "Đã chọn ảnh hoá đơn ✓")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    val ratioMap = members.associate { it.uid to (ratios[it.uid]?.toDoubleOrNull() ?: 0.0) }
                    val customMap = members.associate { it.uid to (customAmounts[it.uid]?.toLongOrNull() ?: 0L) }
                    onConfirm(title, category, amount, payerId, splitType, ratioMap, customMap, receiptUri)
                }
            ) { Text("Lưu") }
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
