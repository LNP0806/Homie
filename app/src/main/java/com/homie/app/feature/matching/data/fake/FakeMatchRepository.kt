package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.domain.AppResult
import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.domain.CompatibilityCalculator
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.Match
import com.homie.app.core.model.MatchRequest
import com.homie.app.core.model.Swipe
import com.homie.app.core.model.User
import com.homie.app.feature.matching.data.Candidate
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.MatchItem
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.MatchRequestItem
import com.homie.app.feature.matching.data.RequestStatus
import com.homie.app.feature.matching.data.SwipeAction
import com.homie.app.feature.matching.data.SwipeOutcome
import com.homie.app.feature.matching.data.conversationIdFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory matching. Seed for `demo_me`: matched with `demo_huy` and `demo_trang`, a pending
 * request sent to `demo_an`, pending requests received from `demo_linh` and `demo_vy` (who are
 * also candidates, so liking them back creates a match), and `demo_minh` / `demo_duc` as fresh candidates.
 */
@Singleton
class FakeMatchRepository internal constructor(
    private val chat: ChatRepository,
    private val clock: () -> Long
) : MatchRepository {

    @Inject
    constructor(chat: ChatRepository) : this(chat, { System.currentTimeMillis() })

    private data class State(
        val swipes: List<Swipe>,
        val requests: List<MatchRequest>,
        val matches: List<Match>
    )

    private val state = MutableStateFlow(seed())

    override fun candidates(userId: String): Flow<List<Candidate>> = state.map { s ->
        val me = FakeDataset.userById(userId)
        val swiped = s.swipes.filter { it.fromUserId == userId }.map { it.toUserId }.toSet()
        val matched = s.matches.filter { userId in it.userIds }.flatMap { it.userIds }.toSet()
        FakeDataset.users
            .filter { it.uid != userId && it.uid !in swiped && it.uid !in matched }
            .map { other ->
                val breakdown = compatibility(userId, other.uid, me, other)
                Candidate(other, breakdown.overallScorePercent, sharedCriteria(breakdown))
            }
            .sortedWith(compareByDescending<Candidate> { it.compatibilityPercent }.thenBy { it.user.displayName })
    }

    override suspend fun swipe(userId: String, targetUserId: String, action: String): AppResult<SwipeOutcome> {
        if (userId == targetUserId) return AppResult.Error("Không thể tự vuốt chính mình")
        if (action !in setOf(SwipeAction.LIKE, SwipeAction.PASS, SwipeAction.SUPER_LIKE)) {
            return AppResult.Error("Hành động không hợp lệ")
        }
        val current = state.value
        if (FakeDataset.userById(targetUserId) == null) return AppResult.Error("Không tìm thấy người dùng")
        if (current.swipes.any { it.fromUserId == userId && it.toUserId == targetUserId }) {
            return AppResult.Error("Bạn đã vuốt người này rồi")
        }
        val now = clock()
        val swipe = Swipe(
            id = "${userId}_$targetUserId",
            fromUserId = userId,
            toUserId = targetUserId,
            action = action,
            createdAt = now
        )
        if (action == SwipeAction.PASS) {
            state.update { it.copy(swipes = it.swipes + swipe) }
            return AppResult.Success(SwipeOutcome(matchCreated = false))
        }
        val liked = current.swipes.any {
            it.fromUserId == targetUserId && it.toUserId == userId && it.action != SwipeAction.PASS
        }
        if (!liked) {
            val request = MatchRequest(
                id = UUID.randomUUID().toString(),
                fromUserId = userId,
                toUserId = targetUserId,
                compatibilityScore = scoreBetween(userId, targetUserId),
                createdAt = now
            )
            state.update { it.copy(swipes = it.swipes + swipe, requests = it.requests + request) }
            return AppResult.Success(SwipeOutcome(matchCreated = false))
        }
        val conversationId = chat.getOrCreateConversation(userId, targetUserId)
        state.update { s ->
            s.copy(
                swipes = s.swipes + swipe,
                requests = s.requests.acceptPending(targetUserId, userId),
                matches = s.matches.withMatch(userId, targetUserId, now)
            )
        }
        return AppResult.Success(SwipeOutcome(matchCreated = true, conversationId = conversationId))
    }

    override suspend fun undoLastSwipe(userId: String): AppResult<String> {
        val s = state.value
        val last = s.swipes.lastOrNull { it.fromUserId == userId }
            ?: return AppResult.Error("Chưa có lượt vuốt nào để hoàn tác")
        if (s.matches.any { userId in it.userIds && last.toUserId in it.userIds }) {
            return AppResult.Error("Không thể hoàn tác sau khi đã ghép đôi")
        }
        state.update { cur ->
            cur.copy(
                swipes = cur.swipes - last,
                requests = cur.requests.filterNot {
                    it.fromUserId == userId && it.toUserId == last.toUserId && it.status == RequestStatus.PENDING
                }
            )
        }
        return AppResult.Success(last.toUserId)
    }

    override fun matches(userId: String): Flow<List<MatchItem>> = state.map { s ->
        s.matches
            .filter { userId in it.userIds }
            .sortedByDescending { it.createdAt }
            .mapNotNull { match ->
                val otherId = match.userIds.first { it != userId }
                FakeDataset.userById(otherId)?.let { MatchItem(match, it, conversationIdFor(userId, otherId)) }
            }
    }

    override fun receivedRequests(userId: String): Flow<List<MatchRequestItem>> = state.map { s ->
        s.requests.filter { it.toUserId == userId }.toItems { it.fromUserId }
    }

    override fun sentRequests(userId: String): Flow<List<MatchRequestItem>> = state.map { s ->
        s.requests.filter { it.fromUserId == userId }.toItems { it.toUserId }
    }

    override suspend fun acceptRequest(userId: String, requestId: String): AppResult<MatchItem> {
        val request = state.value.requests.firstOrNull { it.id == requestId && it.toUserId == userId }
            ?: return AppResult.Error("Không tìm thấy yêu cầu")
        if (request.status != RequestStatus.PENDING) return AppResult.Error("Yêu cầu đã được xử lý")
        val other = FakeDataset.userById(request.fromUserId) ?: return AppResult.Error("Không tìm thấy người dùng")
        val now = clock()
        val conversationId = chat.getOrCreateConversation(userId, other.uid)
        state.update { s ->
            val mySwipe = Swipe(
                id = "${userId}_${other.uid}",
                fromUserId = userId,
                toUserId = other.uid,
                action = SwipeAction.LIKE,
                createdAt = now
            )
            val hasSwiped = s.swipes.any { it.fromUserId == userId && it.toUserId == other.uid }
            s.copy(
                swipes = if (hasSwiped) s.swipes else s.swipes + mySwipe,
                requests = s.requests.map {
                    if (it.id == requestId) it.copy(status = RequestStatus.ACCEPTED) else it
                },
                matches = s.matches.withMatch(userId, other.uid, now)
            )
        }
        val match = state.value.matches.first { userId in it.userIds && other.uid in it.userIds }
        return AppResult.Success(MatchItem(match, other, conversationId))
    }

    override suspend fun declineRequest(userId: String, requestId: String): AppResult<Unit> =
        changePendingRequest(requestId, RequestStatus.DECLINED) { it.toUserId == userId }

    override suspend fun withdrawRequest(userId: String, requestId: String): AppResult<Unit> =
        changePendingRequest(requestId, RequestStatus.CANCELLED) { it.fromUserId == userId }

    override suspend fun unmatch(userId: String, matchId: String): AppResult<Unit> {
        if (state.value.matches.none { it.id == matchId && userId in it.userIds }) {
            return AppResult.Error("Không tìm thấy kết nối")
        }
        state.update { s -> s.copy(matches = s.matches.filterNot { it.id == matchId }) }
        return AppResult.Success(Unit)
    }

    private fun changePendingRequest(
        requestId: String,
        newStatus: String,
        isAllowed: (MatchRequest) -> Boolean
    ): AppResult<Unit> {
        val request = state.value.requests.firstOrNull { it.id == requestId && isAllowed(it) }
            ?: return AppResult.Error("Không tìm thấy yêu cầu")
        if (request.status != RequestStatus.PENDING) return AppResult.Error("Yêu cầu đã được xử lý")
        state.update { s ->
            s.copy(requests = s.requests.map { if (it.id == requestId) it.copy(status = newStatus) else it })
        }
        return AppResult.Success(Unit)
    }

    private fun List<MatchRequest>.toItems(otherId: (MatchRequest) -> String): List<MatchRequestItem> =
        sortedByDescending { it.createdAt }.mapNotNull { request ->
            FakeDataset.userById(otherId(request))?.let { MatchRequestItem(request, it) }
        }

    private fun List<MatchRequest>.acceptPending(fromUserId: String, toUserId: String): List<MatchRequest> =
        map {
            if (it.fromUserId == fromUserId && it.toUserId == toUserId && it.status == RequestStatus.PENDING) {
                it.copy(status = RequestStatus.ACCEPTED)
            } else {
                it
            }
        }

    private fun List<Match>.withMatch(userA: String, userB: String, now: Long): List<Match> =
        if (any { userA in it.userIds && userB in it.userIds }) {
            this
        } else {
            this + Match(
                id = UUID.randomUUID().toString(),
                userIds = listOf(userA, userB).sorted(),
                compatibilityScore = scoreBetween(userA, userB),
                createdAt = now
            )
        }

    private fun scoreBetween(userA: String, userB: String): Int =
        compatibility(userA, userB, FakeDataset.userById(userA), FakeDataset.userById(userB)).overallScorePercent

    private fun compatibility(idA: String, idB: String, userA: User?, userB: User?): CompatibilityBreakdown =
        CompatibilityCalculator.calculate(
            profileA = FakeDataset.profileById(idA) ?: LifestyleProfile(uid = idA),
            profileB = FakeDataset.profileById(idB) ?: LifestyleProfile(uid = idB),
            genderA = userA?.gender ?: "any",
            genderB = userB?.gender ?: "any"
        )

    private fun sharedCriteria(breakdown: CompatibilityBreakdown): List<String> =
        breakdown.criteriaScores.entries
            .sortedByDescending { it.value }
            .take(3)
            .map { CRITERION_LABELS[it.key] ?: it.key }

    private fun seed(): State {
        val now = clock()
        val day = 24 * 60 * 60_000L
        fun swipe(from: String, to: String, action: String, ago: Long) = Swipe(
            id = "${from}_$to",
            fromUserId = from,
            toUserId = to,
            action = action,
            createdAt = now - ago
        )
        fun request(from: String, to: String, ago: Long) = MatchRequest(
            id = "seed_req_${from}_$to",
            fromUserId = from,
            toUserId = to,
            compatibilityScore = scoreBetween(from, to),
            createdAt = now - ago
        )
        fun match(other: String, ago: Long) = Match(
            id = "seed_match_$other",
            userIds = listOf(DEMO_USER_ID, other).sorted(),
            compatibilityScore = scoreBetween(DEMO_USER_ID, other),
            createdAt = now - ago
        )
        return State(
            swipes = listOf(
                swipe("demo_huy", DEMO_USER_ID, SwipeAction.LIKE, 6 * day),
                swipe(DEMO_USER_ID, "demo_huy", SwipeAction.LIKE, 6 * day - 1),
                swipe("demo_trang", DEMO_USER_ID, SwipeAction.LIKE, 4 * day),
                swipe(DEMO_USER_ID, "demo_trang", SwipeAction.LIKE, 4 * day - 1),
                swipe(DEMO_USER_ID, "demo_an", SwipeAction.LIKE, 2 * day),
                swipe("demo_linh", DEMO_USER_ID, SwipeAction.LIKE, day),
                swipe("demo_vy", DEMO_USER_ID, SwipeAction.SUPER_LIKE, day / 2)
            ),
            requests = listOf(
                request(DEMO_USER_ID, "demo_an", 2 * day),
                request("demo_linh", DEMO_USER_ID, day),
                request("demo_vy", DEMO_USER_ID, day / 2)
            ),
            matches = listOf(match("demo_huy", 6 * day), match("demo_trang", 4 * day))
        )
    }

    private companion object {
        val CRITERION_LABELS = mapOf(
            "sleep" to "Giờ giấc",
            "cleanliness" to "Sạch sẽ",
            "smoking" to "Hút thuốc",
            "pets" to "Thú cưng",
            "cooking" to "Nấu ăn",
            "guests" to "Khách ghé chơi",
            "noise" to "Độ ồn"
        )
    }
}
