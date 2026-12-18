package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.ALREADY_REVIEWED_MESSAGE
import com.homie.app.feature.matching.data.ReviewRatings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeReviewRepositoryTest {

    private val repo = FakeReviewRepository { 1_800_000_000_000L }
    private val me = DEMO_USER_ID
    private val fours = ReviewRatings(4, 4, 4, 4, 4)

    @Test
    fun received_isNewestFirst_withAverageRoundedToOneDecimal() = runBlocking {
        val summary = repo.received(me).first()

        assertEquals(3, summary.items.size)
        assertEquals(summary.items.map { it.review.createdAt }.sortedDescending(), summary.items.map { it.review.createdAt })
        // seeds: (5+4+5+5+4)/5=4.6, (4+4+5+4+4)/5=4.2, (5+5+5+4+5)/5=4.8 -> mean 4.5333 -> 4.5
        assertEquals(4.5, summary.average!!, 0.0001)
    }

    @Test
    fun received_noReviews_hasNoAverage() = runBlocking {
        val summary = repo.received("demo_minh").first()

        assertTrue(summary.items.isEmpty())
        assertNull(summary.average)
    }

    @Test
    fun submit_addsReviewToTargetAndMovesAverage() = runBlocking {
        val result = repo.submit(me, "demo_minh", ReviewRatings(5, 5, 5, 5, 4), " Bạn tốt ")

        val review = (result as AppResult.Success).data
        assertEquals("Bạn tốt", review.comment)
        val summary = repo.received("demo_minh").first()
        assertEquals(1, summary.items.size)
        assertEquals(4.8, summary.average!!, 0.0001)
        assertEquals(3, repo.received(me).first().items.size) // my own list unchanged
    }

    @Test
    fun submit_selfReviewIsRejected() = runBlocking {
        assertTrue(repo.submit(me, me, fours, "") is AppResult.Error)
        assertEquals(3, repo.received(me).first().items.size)
    }

    @Test
    fun submit_ratingOutOfRangeOrUnknownTargetIsRejected() = runBlocking {
        assertTrue(repo.submit(me, "demo_minh", ReviewRatings(0, 4, 4, 4, 4), "") is AppResult.Error)
        assertTrue(repo.submit(me, "demo_minh", ReviewRatings(6, 4, 4, 4, 4), "") is AppResult.Error)
        assertTrue(repo.submit(me, "ghost", fours, "") is AppResult.Error)
    }

    @Test
    fun submit_secondReviewOfTheSameUserIsRejected() = runBlocking {
        val first = repo.submit(me, "demo_minh", fours, "Một") as AppResult.Success
        assertEquals("${me}_demo_minh", first.data.id)

        val second = repo.submit(me, "demo_minh", ReviewRatings(1, 1, 1, 1, 1), "Hai")

        assertEquals(ALREADY_REVIEWED_MESSAGE, (second as AppResult.Error).message)
        assertEquals(listOf("Một"), repo.received("demo_minh").first().items.map { it.review.comment })
        assertTrue(repo.submit(me, "demo_trang", fours, "") is AppResult.Success) // another target is still allowed
    }
}
