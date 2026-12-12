package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Review
import com.homie.app.feature.matching.data.ALREADY_REVIEWED_MESSAGE
import com.homie.app.feature.matching.data.ReviewItem
import com.homie.app.feature.matching.data.ReviewRatings
import com.homie.app.feature.matching.data.ReviewRepository
import com.homie.app.feature.matching.data.ReviewSummary
import com.homie.app.feature.matching.data.overallRating
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.round

/** In-memory reviews, seeded with three reviews received by `demo_me`. */
@Singleton
class FakeReviewRepository internal constructor(private val clock: () -> Long) : ReviewRepository {

    @Inject
    constructor() : this({ System.currentTimeMillis() })

    private val state = MutableStateFlow(seed())

    override fun received(userId: String): Flow<ReviewSummary> = state.map { list ->
        val mine = list.filter { it.targetUserId == userId }.sortedByDescending { it.createdAt }
        ReviewSummary(
            items = mine.map { ReviewItem(it, FakeDataset.userById(it.fromUserId)) },
            average = if (mine.isEmpty()) null else round(mine.map { it.overallRating() }.average() * 10) / 10
        )
    }

    override suspend fun submit(
        fromUserId: String,
        targetUserId: String,
        ratings: ReviewRatings,
        comment: String
    ): AppResult<Review> {
        if (fromUserId == targetUserId) return AppResult.Error("Bạn không thể tự đánh giá chính mình")
        if (FakeDataset.userById(targetUserId) == null) return AppResult.Error("Không tìm thấy người dùng")
        if (ratings.asList().any { it !in 1..5 }) return AppResult.Error("Mỗi tiêu chí phải từ 1 đến 5 sao")
        val id = "${fromUserId}_$targetUserId"
        if (state.value.any { it.fromUserId == fromUserId && it.targetUserId == targetUserId }) {
            return AppResult.Error(ALREADY_REVIEWED_MESSAGE)
        }
        val review = Review(
            id = id,
            fromUserId = fromUserId,
            targetUserId = targetUserId,
            cleanlinessRating = ratings.cleanliness,
            punctualityRating = ratings.punctuality,
            respectRating = ratings.respect,
            communicationRating = ratings.communication,
            reliabilityRating = ratings.reliability,
            comment = comment.trim(),
            createdAt = clock()
        )
        state.update { it + review }
        return AppResult.Success(review)
    }

    private fun seed(): List<Review> {
        val now = clock()
        val day = 24 * 60 * 60_000L
        fun review(from: String, ratings: List<Int>, comment: String, ago: Long) = Review(
            id = "seed_review_$from",
            fromUserId = from,
            targetUserId = DEMO_USER_ID,
            cleanlinessRating = ratings[0],
            punctualityRating = ratings[1],
            respectRating = ratings[2],
            communicationRating = ratings[3],
            reliabilityRating = ratings[4],
            comment = comment,
            createdAt = now - ago
        )
        return listOf(
            review("demo_trang", listOf(5, 4, 5, 5, 4), "Ở chung rất thoải mái, dọn dẹp đúng lịch.", 2 * day),
            review("demo_huy", listOf(4, 4, 5, 4, 4), "Hay trao đổi trước khi có khách tới.", 9 * day),
            review("demo_linh", listOf(5, 5, 5, 4, 5), "Đúng hẹn và rất tôn trọng không gian chung.", 20 * day)
        )
    }
}
