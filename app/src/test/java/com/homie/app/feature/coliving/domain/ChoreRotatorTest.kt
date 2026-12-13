package com.homie.app.feature.coliving.domain

import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.feature.coliving.data.ChoreLog
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth
import java.time.ZoneId

class ChoreRotatorTest {

    @Test
    fun nextAssignee_wrapsAroundRotationOrder() {
        val order = listOf("u1", "u2", "u3")
        assertEquals("u2", ChoreRotator.nextAssignee("u1", order))
        assertEquals("u3", ChoreRotator.nextAssignee("u2", order))
        assertEquals("u1", ChoreRotator.nextAssignee("u3", order))
        assertEquals("u1", ChoreRotator.nextAssignee("unknown", order))
        assertEquals("u1", ChoreRotator.nextAssignee("u1", emptyList()))
    }

    @Test
    fun monthlyLeaderboard_countsOnlyTargetMonthAndSortsDescending() {
        val zone = ZoneId.of("UTC")
        val target = YearMonth.of(2026, 12)
        val decMillis = target.atDay(10).atStartOfDay(zone).toInstant().toEpochMilli()
        val novMillis = YearMonth.of(2026, 11).atDay(10).atStartOfDay(zone).toInstant().toEpochMilli()

        val members = listOfNotNull(
            FakeDataset.userById("demo_me"),
            FakeDataset.userById("demo_linh"),
            FakeDataset.userById("demo_trang")
        )
        val logs = listOf(
            ChoreLog(id = "1", completedByUserId = "demo_linh", completedAt = decMillis),
            ChoreLog(id = "2", completedByUserId = "demo_linh", completedAt = decMillis),
            ChoreLog(id = "3", completedByUserId = "demo_me", completedAt = decMillis),
            ChoreLog(id = "4", completedByUserId = "demo_trang", completedAt = novMillis)
        )

        val board = ChoreRotator.monthlyLeaderboard(logs, members, target, zone)
        assertEquals("demo_linh", board[0].user.uid)
        assertEquals(2, board[0].completedCount)
        assertEquals("demo_me", board[1].user.uid)
        assertEquals(1, board[1].completedCount)
        assertEquals("demo_trang", board[2].user.uid)
        assertEquals(0, board[2].completedCount)
    }
}
