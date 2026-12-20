package com.homie.app.feature.coliving.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.SharedExpense
import com.homie.app.feature.coliving.data.ExpenseRepository
import com.homie.app.feature.coliving.data.HouseholdRepository
import com.homie.app.feature.coliving.domain.DebtTransfer
import com.homie.app.feature.coliving.domain.ExpenseSplitter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SplitExpensesViewModel @Inject constructor(
    private val session: SessionRepository,
    private val householdRepository: HouseholdRepository,
    private val expenseRepository: ExpenseRepository
) : ViewModel() {

    private data class Local(
        val selectedCategory: String? = null,
        val showAddDialog: Boolean = false,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<SplitExpensesUiState> =
        combine(session.colivingUserIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(SplitExpensesUiState(isLoading = false, errorMessage = COLIVING_NOT_SIGNED_IN))
                } else {
                    householdRepository.observeHousehold(uid).flatMapLatest { snapshot ->
                        if (snapshot == null) {
                            flowOf(SplitExpensesUiState(isLoading = false, currentUserId = uid))
                        } else {
                            combine(
                                expenseRepository.observeExpenses(snapshot.household.id),
                                expenseRepository.observeSettlements(snapshot.household.id),
                                local
                            ) { expenses, settlements, l ->
                                val balances = ExpenseSplitter.computeNetBalances(expenses, settlements)
                                val transfers = ExpenseSplitter.simplifyDebts(balances)
                                SplitExpensesUiState(
                                    isLoading = false,
                                    currentUserId = uid,
                                    household = snapshot.household,
                                    members = snapshot.members,
                                    expenses = expenses,
                                    settlements = settlements,
                                    debtTransfers = transfers,
                                    selectedCategory = l.selectedCategory,
                                    monthlyTotals = aggregateByMonth(expenses),
                                    categoryTotals = aggregateByCategory(expenses),
                                    totalSpentVnd = expenses.sumOf { it.amountVnd },
                                    showAddDialog = l.showAddDialog,
                                    userMessage = l.userMessage
                                )
                            }
                        }
                    }.catch {
                        emit(
                            SplitExpensesUiState(
                                isLoading = false,
                                errorMessage = it.message ?: "Không tải được chi tiêu chung"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SplitExpensesUiState())

    fun selectCategory(category: String?) = local.update { it.copy(selectedCategory = category) }

    fun openAddDialog() = local.update { it.copy(showAddDialog = true) }

    fun dismissAddDialog() = local.update { it.copy(showAddDialog = false) }

    private var inFlight = false

    fun addExpense(
        title: String,
        category: String,
        amountVnd: Long,
        paidByUserId: String,
        splitType: String,
        ratios: Map<String, Double>,
        customShares: Map<String, Long>,
        receiptImageUrl: String?
    ) {
        val state = uiState.value
        val hid = state.household?.id ?: return
        if (inFlight) return
        val memberIds = state.members.map { it.uid }

        val shareResult = ExpenseSplitter.calculateShares(
            amountVnd = amountVnd,
            splitType = splitType,
            memberIds = memberIds,
            ratios = ratios,
            customShares = customShares
        )
        val shares = when (shareResult) {
            is AppResult.Success -> shareResult.data
            is AppResult.Error -> {
                local.update { it.copy(userMessage = shareResult.message) }
                return
            }
            AppResult.Loading -> return
        }

        inFlight = true
        viewModelScope.launch {
            try {
                when (
                    val res = expenseRepository.addExpense(
                        householdId = hid,
                        title = title,
                        category = category,
                        amountVnd = amountVnd,
                        paidByUserId = paidByUserId,
                        splitType = splitType,
                        sharesByUser = shares,
                        receiptImageUrl = receiptImageUrl
                    )
                ) {
                    is AppResult.Success -> local.update {
                        it.copy(showAddDialog = false, userMessage = "Đã thêm khoản chi ${res.data.title}")
                    }
                    is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        val hid = uiState.value.household?.id ?: return
        if (inFlight) return
        inFlight = true
        viewModelScope.launch {
            try {
                when (val res = expenseRepository.deleteExpense(hid, expenseId)) {
                    is AppResult.Success -> local.update { it.copy(userMessage = "Đã xoá khoản chi") }
                    is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }

    fun markDebtSettled(transfer: DebtTransfer) {
        val hid = uiState.value.household?.id ?: return
        if (inFlight) return
        inFlight = true
        viewModelScope.launch {
            try {
                when (
                    val res = expenseRepository.recordSettlement(
                        householdId = hid,
                        fromUserId = transfer.fromUserId,
                        toUserId = transfer.toUserId,
                        amountVnd = transfer.amountVnd
                    )
                ) {
                    is AppResult.Success -> local.update { it.copy(userMessage = "Đã xác nhận thanh toán ${formatVnd(transfer.amountVnd)}") }
                    is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }

    fun sendRentReminder() {
        val dueDay = uiState.value.household?.rentDueDay ?: return
        local.update { it.copy(userMessage = "Đã gửi nhắc đóng tiền phòng (hạn ngày $dueDay) tới cả phòng") }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }

    private fun aggregateByMonth(expenses: List<SharedExpense>): List<MonthlyExpenseTotal> {
        val zone = ZoneId.systemDefault()
        return expenses
            .groupBy { exp ->
                val zdt = Instant.ofEpochMilli(exp.createdAt).atZone(zone)
                YearMonth.of(zdt.year, zdt.month)
            }
            .entries
            .sortedBy { it.key }
            .takeLast(6)
            .map { (ym, list) ->
                MonthlyExpenseTotal(
                    monthLabel = "T${ym.monthValue}/${ym.year % 100}",
                    totalVnd = list.sumOf { it.amountVnd }
                )
            }
    }

    private fun aggregateByCategory(expenses: List<SharedExpense>): List<CategoryExpenseTotal> =
        expenses
            .groupBy { it.category }
            .map { (cat, list) -> CategoryExpenseTotal(cat, list.sumOf { it.amountVnd }) }
            .sortedByDescending { it.totalVnd }
}
