package com.homie.app.feature.matching.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Review
import com.homie.app.core.model.User
import kotlinx.coroutines.flow.Flow

/** One 1-5 rating per review criterion. */
data class ReviewRatings(
    val cleanliness: Int,
    val punctuality: Int,
    val respect: Int,
    val communication: Int,
    val reliability: Int
) {
    fun asList(): List<Int> = listOf(cleanliness, punctuality, respect, communication, reliability)
}

/** Mean of the five criteria of a review. */
fun Review.overallRating(): Double =
    (cleanlinessRating + punctualityRating + respectRating + communicationRating + reliabilityRating) / 5.0

data class ReviewItem(val review: Review, val author: User?)

/** Reviews received by a user; [average] is null when there are none, otherwise rounded to one decimal. */
data class ReviewSummary(val items: List<ReviewItem>, val average: Double?)

/** Shown when a reviewer submits a second review about the same user. */
const val ALREADY_REVIEWED_MESSAGE = "Bạn đã đánh giá người này rồi"

interface ReviewRepository {
    /** Reviews received by [userId], newest first. */
    fun received(userId: String): Flow<ReviewSummary>

    suspend fun submit(
        fromUserId: String,
        targetUserId: String,
        ratings: ReviewRatings,
        comment: String
    ): AppResult<Review>
}
