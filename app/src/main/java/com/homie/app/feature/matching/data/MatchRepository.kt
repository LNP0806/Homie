package com.homie.app.feature.matching.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Match
import com.homie.app.core.model.MatchRequest
import com.homie.app.core.model.User
import kotlinx.coroutines.flow.Flow

/** Values of `Swipe.action`. */
object SwipeAction {
    const val LIKE = "like"
    const val PASS = "pass"
    const val SUPER_LIKE = "super_like"
}

/** Values of `MatchRequest.status`. */
object RequestStatus {
    const val PENDING = "pending"
    const val ACCEPTED = "accepted"
    const val DECLINED = "declined"
    const val CANCELLED = "cancelled"
}

/** A user shown on a Match Explorer card. */
data class Candidate(
    val user: User,
    val compatibilityPercent: Int,
    /** Up to three strongest shared criteria, already in display language. */
    val sharedCriteria: List<String>
)

data class SwipeOutcome(
    val matchCreated: Boolean,
    /** Conversation of the new match; null when [matchCreated] is false. */
    val conversationId: String? = null
)

data class MatchRequestItem(val request: MatchRequest, val otherUser: User)

data class MatchItem(val match: Match, val otherUser: User, val conversationId: String)

/** Candidates, swipes, match requests and matches. Every call is made on behalf of [userId]. */
interface MatchRepository {
    /** Users not yet swiped nor matched, best compatibility first. */
    fun candidates(userId: String): Flow<List<Candidate>>

    /** Records the swipe; a like/super-like on someone who liked [userId] creates a match and a conversation. */
    suspend fun swipe(userId: String, targetUserId: String, action: String): AppResult<SwipeOutcome>

    /** Removes the user's most recent swipe and returns the target user id; fails once it led to a match. */
    suspend fun undoLastSwipe(userId: String): AppResult<String>

    fun matches(userId: String): Flow<List<MatchItem>>

    /** Requests sent to [userId], newest first, any status. */
    fun receivedRequests(userId: String): Flow<List<MatchRequestItem>>

    /** Requests sent by [userId], newest first, any status. */
    fun sentRequests(userId: String): Flow<List<MatchRequestItem>>

    suspend fun acceptRequest(userId: String, requestId: String): AppResult<MatchItem>

    suspend fun declineRequest(userId: String, requestId: String): AppResult<Unit>

    suspend fun withdrawRequest(userId: String, requestId: String): AppResult<Unit>

    suspend fun unmatch(userId: String, matchId: String): AppResult<Unit>
}
