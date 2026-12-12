package com.homie.app.feature.matching.ui

import com.homie.app.core.model.User
import com.homie.app.feature.matching.data.ReviewItem
import com.homie.app.feature.matching.data.ReviewRatings

enum class ReviewCriterion(val label: String) {
    CLEANLINESS("Sạch sẽ"),
    PUNCTUALITY("Đúng giờ"),
    RESPECT("Tôn trọng"),
    COMMUNICATION("Giao tiếp"),
    RELIABILITY("Đáng tin cậy")
}

/** Write-review dialog; ratings are 1-5 per criterion and absent until the user taps a star. */
data class WriteReviewForm(
    val targetUserId: String? = null,
    val ratings: Map<ReviewCriterion, Int> = emptyMap(),
    val comment: String = "",
    val error: String? = null
) {
    /** Submit stays disabled until a target is chosen and every criterion has a rating. */
    val canSubmit: Boolean get() = targetUserId != null && ReviewCriterion.entries.all { it in ratings }

    fun toRatings(): ReviewRatings? {
        if (!canSubmit) return null
        fun r(c: ReviewCriterion) = ratings.getValue(c)
        return ReviewRatings(
            cleanliness = r(ReviewCriterion.CLEANLINESS),
            punctuality = r(ReviewCriterion.PUNCTUALITY),
            respect = r(ReviewCriterion.RESPECT),
            communication = r(ReviewCriterion.COMMUNICATION),
            reliability = r(ReviewCriterion.RELIABILITY)
        )
    }
}

data class ReviewsUiState(
    val isLoading: Boolean = true,
    val reviews: List<ReviewItem> = emptyList(),
    /** Average overall rating rounded to one decimal; null when there are no reviews. */
    val average: Double? = null,
    /** Matched users the viewer can review. */
    val partners: List<User> = emptyList(),
    /** Non-null while the write dialog is open. */
    val form: WriteReviewForm? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
)
