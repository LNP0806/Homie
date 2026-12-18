package com.homie.app.feature.coliving.ui

import com.homie.app.core.model.Chore
import com.homie.app.core.model.Household
import com.homie.app.core.model.User
import com.homie.app.feature.coliving.data.ChoreLog
import com.homie.app.feature.coliving.domain.ChoreLeaderboardEntry

data class ChoresUiState(
    val isLoading: Boolean = true,
    val currentUserId: String = "",
    val household: Household? = null,
    val members: List<User> = emptyList(),
    val chores: List<Chore> = emptyList(),
    val logs: List<ChoreLog> = emptyList(),
    val leaderboard: List<ChoreLeaderboardEntry> = emptyList(),
    /** null = all days, 1..7 = Mon..Sun */
    val selectedDayOfWeek: Int? = null,
    val showCreateDialog: Boolean = false,
    val completingChore: Chore? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    val filteredChores: List<Chore>
        get() = if (selectedDayOfWeek == null) chores else chores.filter { it.dayOfWeek == selectedDayOfWeek }
}
