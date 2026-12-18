package com.homie.app.feature.matching.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Review
import com.homie.app.feature.matching.data.ALREADY_REVIEWED_MESSAGE
import com.homie.app.feature.matching.data.ReviewItem
import com.homie.app.feature.matching.data.ReviewRatings
import com.homie.app.feature.matching.data.ReviewRepository
import com.homie.app.feature.matching.data.ReviewSummary
import com.homie.app.feature.matching.data.overallRating
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.round

/**
 * Cloud Firestore reviews. The average is computed from the reviews on read: without a trusted server nobody
 * can write `users.trustScore`, so it stays unchanged. Review ids are `{fromUserId}_{targetUserId}`: one review per pair.
 */
class FirestoreReviewRepository(
    private val db: FirebaseFirestore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ReviewRepository {

    private fun reviews() = db.collection(FirestoreCollections.REVIEWS)

    override fun received(userId: String): Flow<ReviewSummary> = flow {
        val cache = UserCache(db)
        emitAll(
            reviews().whereEqualTo("targetUserId", userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .asFlow<Review>()
                .map { found ->
                    val authors = cache.resolve(found.map { it.fromUserId })
                    ReviewSummary(
                        items = found.map { ReviewItem(it, authors[it.fromUserId]) },
                        average = if (found.isEmpty()) null else round(found.map { it.overallRating() }.average() * 10) / 10
                    )
                }
        )
    }

    override suspend fun submit(
        fromUserId: String,
        targetUserId: String,
        ratings: ReviewRatings,
        comment: String
    ): AppResult<Review> = cloudCall {
        if (fromUserId == targetUserId) fail("Bạn không thể tự đánh giá chính mình")
        if (db.loadUsers(listOf(targetUserId))[targetUserId] == null) fail("Không tìm thấy người dùng")
        if (ratings.asList().any { it !in 1..5 }) fail("Mỗi tiêu chí phải từ 1 đến 5 sao")
        // One review per reviewer-target pair: the id is deterministic and the rules allow create only.
        val ref = reviews().document("${fromUserId}_$targetUserId")
        val review = Review(
            id = ref.id,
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
        db.runTransaction { tx ->
            if (tx.get(ref).exists()) fail(ALREADY_REVIEWED_MESSAGE)
            tx.set(
                ref,
                mapOf(
                    "id" to review.id,
                    "fromUserId" to fromUserId,
                    "targetUserId" to targetUserId,
                    "cleanlinessRating" to review.cleanlinessRating,
                    "punctualityRating" to review.punctualityRating,
                    "respectRating" to review.respectRating,
                    "communicationRating" to review.communicationRating,
                    "reliabilityRating" to review.reliabilityRating,
                    "comment" to review.comment,
                    "reply" to null,
                    "createdAt" to review.createdAt
                )
            )
            Unit
        }.await()
        review
    }
}
