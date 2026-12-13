package com.homie.app.feature.coliving.ui

import com.homie.app.core.model.Household
import com.homie.app.core.model.SharedExpense
import com.homie.app.core.model.User
import com.homie.app.feature.coliving.data.Settlement
import com.homie.app.feature.coliving.domain.DebtTransfer

data class MonthlyExpenseTotal(
    val monthLabel: String,
    val totalVnd: Long
)

data class CategoryExpenseTotal(
    val category: String,
    val totalVnd: Long
)

data class SplitExpensesUiState(
    val isLoading: Boolean = true,
    val currentUserId: String = "",
    val household: Household? = null,
    val members: List<User> = emptyList(),
    val expenses: List<SharedExpense> = emptyList(),
    val settlements: List<Settlement> = emptyList(),
    val debtTransfers: List<DebtTransfer> = emptyList(),
    val selectedCategory: String? = null,
    val monthlyTotals: List<MonthlyExpenseTotal> = emptyList(),
    val categoryTotals: List<CategoryExpenseTotal> = emptyList(),
    val totalSpentVnd: Long = 0L,
    val showAddDialog: Boolean = false,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    val filteredExpenses: List<SharedExpense>
        get() = if (selectedCategory == null) expenses else expenses.filter { it.category == selectedCategory }
}
