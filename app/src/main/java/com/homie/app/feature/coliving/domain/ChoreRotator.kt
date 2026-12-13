package com.homie.app.feature.coliving.domain

import com.homie.app.core.model.User
import com.homie.app.feature.coliving.data.ChoreLog
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class ChoreLeaderboardEntry(
    val user: User,
    val completedCount: Int
)

/**
 * Pure domain logic for weekly chore rotation and monthly leaderboard ranking.
 */
object ChoreRotator {

    /**
     * Returns the next user in [rotationOrder] after [currentUserId].
     * Wraps around to the first member; falls back to [currentUserId] if [rotationOrder] is empty.
     */
    fun nextAssignee(currentUserId: String, rotationOrder: List<String>): String {
        val order = rotationOrder.distinct()
        if (order.isEmpty()) return currentUserId
        val idx = order.indexOf(currentUserId)
        return if (idx == -1) order.first() else order[(idx + 1) % order.size]
    }

    /**
     * Ranks [members] by number of chores completed during [targetMonth], descending.
     */
    fun monthlyLeaderboard(
        logs: List<ChoreLog>,
        members: List<User>,
        targetMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ChoreLeaderboardEntry> {
        val countsByUser = logs
            .filter { log ->
                val month = Instant.ofEpochMilli(log.completedAt).atZone(zoneId).let {
                    YearMonth.of(it.year, it.month)
                }
                month == targetMonth
            }
            .groupingBy { it.completedByUserId }
            .eachCount()

        return members
            .map { user -> ChoreLeaderboardEntry(user = user, completedCount = countsByUser[user.uid] ?: 0) }
            .sortedWith(compareByDescending<ChoreLeaderboardEntry> { it.completedCount }.thenBy { it.user.displayName })
    }
}
