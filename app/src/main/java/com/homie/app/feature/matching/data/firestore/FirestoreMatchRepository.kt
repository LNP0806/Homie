package com.homie.app.feature.matching.data.firestore

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.domain.AppResult
import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.domain.CompatibilityCalculator
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.Match
import com.homie.app.core.model.MatchRequest
import com.homie.app.core.model.Swipe
import com.homie.app.core.model.User
import com.homie.app.feature.matching.data.Candidate
import com.homie.app.feature.matching.data.MatchItem
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.MatchRequestItem
import com.homie.app.feature.matching.data.RequestStatus
import com.homie.app.feature.matching.data.SwipeAction
import com.homie.app.feature.matching.data.SwipeOutcome
import com.homie.app.feature.matching.data.conversationIdFor
import com.homie.app.feature.matching.data.sharedCriteriaLabels
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Cloud Firestore matching. Ids are deterministic (`swipes/{from}_{to}`, `matches/match_{sortedA}_{sortedB}`,
 * `conversations/conv_{sortedA}_{sortedB}`) so a mutual like or an accepted request creates the match and the
 * conversation once, atomically, whichever side acts first or if both act at the same time.
 */
class FirestoreMatchRepository(
    private val db: FirebaseFirestore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : MatchRepository {

    private fun swipes() = db.collection(FirestoreCollections.SWIPES)
    private fun matches() = db.collection(FirestoreCollections.MATCHES)
    private fun conversations() = db.collection(FirestoreCollections.CONVERSATIONS)
    private fun requests() = db.collection(FirestoreCollections.MATCH_REQUESTS)
    private fun users() = db.collection(FirestoreCollections.USERS)

    private class Pool(val me: User?, val myProfile: LifestyleProfile, val others: List<Pair<User, LifestyleProfile>>)

    // shortcut: reads up to CANDIDATE_POOL_LIMIT users client-side, upgrade to a server-side candidate index when users > 200
    private suspend fun loadPool(userId: String): Pool {
        val profiles = db.collection(FirestoreCollections.LIFESTYLE_PROFILES).limit(CANDIDATE_POOL_LIMIT).get().await()
            .documents.mapNotNull { doc -> doc.toObject(LifestyleProfile::class.java)?.copy(uid = doc.id) }
            .associateBy { it.uid }
        val everyone = users().limit(CANDIDATE_POOL_LIMIT).get().await()
            .documents.mapNotNull { doc -> doc.toUser() }
        val me = everyone.firstOrNull { it.uid == userId } ?: db.loadUsers(listOf(userId))[userId]
        val others = everyone
            .filter { it.uid != userId && it.isProfileVisible }
            .map { it to (profiles[it.uid] ?: LifestyleProfile(uid = it.uid)) }
        return Pool(me, profiles[userId] ?: db.loadProfile(userId), others)
    }

    override fun candidates(userId: String): Flow<List<Candidate>> = flow {
        val pool = loadPool(userId)
        emitAll(
            combine(
                swipes().whereEqualTo("fromUserId", userId).asFlow<Swipe>(),
                matches().whereArrayContains("userIds", userId).asFlow<Match>()
            ) { swiped, matched ->
                val swipedIds = swiped.map { it.toUserId }.toSet()
                val matchedIds = matched.flatMap { it.userIds }.toSet()
                pool.others
                    .filter { (user, _) -> user.uid !in swipedIds && user.uid !in matchedIds }
                    .map { (user, profile) ->
                        val breakdown = compatibility(pool.myProfile, profile, pool.me, user)
                        Candidate(user, breakdown.overallScorePercent, sharedCriteriaLabels(breakdown))
                    }
                    .sortedWith(compareByDescending<Candidate> { it.compatibilityPercent }.thenBy { it.user.displayName })
            }
        )
    }

    override suspend fun swipe(userId: String, targetUserId: String, action: String): AppResult<SwipeOutcome> =
        cloudCall {
            if (userId == targetUserId) fail("Không thể tự vuốt chính mình")
            if (action !in setOf(SwipeAction.LIKE, SwipeAction.PASS, SwipeAction.SUPER_LIKE)) {
                fail("Hành động không hợp lệ")
            }
            val now = clock()
            val score = if (action == SwipeAction.PASS) 0 else scoreBetween(userId, targetUserId)
            val swipeRef = swipes().document("${userId}_$targetUserId")
            val reverseRef = swipes().document("${targetUserId}_$userId")
            val matchRef = matches().document(matchIdFor(userId, targetUserId))
            val conversationRef = conversations().document(conversationIdFor(userId, targetUserId))

            db.runTransaction { tx ->
                // All reads first: a Firestore transaction cannot read after it has written.
                val existing = tx.get(swipeRef)
                val reverse = tx.get(reverseRef)
                val target = tx.get(users().document(targetUserId))
                if (existing.exists()) fail("Bạn đã vuốt người này rồi")
                if (!target.exists()) fail("Không tìm thấy người dùng")

                val swipe = swipeMap(swipeRef.id, userId, targetUserId, action, now)
                if (action == SwipeAction.PASS) {
                    tx.set(swipeRef, swipe)
                    return@runTransaction SwipeOutcome(matchCreated = false)
                }
                val reverseLiked = reverse.exists() && reverse.getString("action") != SwipeAction.PASS
                val reverseRequestRef = if (reverseLiked) {
                    requests().document(swipeRequestId(targetUserId, userId, reverse.getLong("createdAt") ?: 0L))
                } else {
                    null
                }
                val reverseRequest = reverseRequestRef?.let { tx.get(it) }
                val reverseStatus = reverseRequest?.takeIf { it.exists() }?.getString("status")
                val reverseStillActive = reverseLiked &&
                    reverseStatus != RequestStatus.DECLINED &&
                    reverseStatus != RequestStatus.CANCELLED
                if (!reverseStillActive) {
                    tx.set(swipeRef, swipe)
                    val requestId = swipeRequestId(userId, targetUserId, now)
                    tx.set(requests().document(requestId), requestMap(requestId, userId, targetUserId, score, now))
                    return@runTransaction SwipeOutcome(matchCreated = false)
                }

                val matchExists = tx.get(matchRef).exists()
                val conversationExists = tx.get(conversationRef).exists()

                tx.set(swipeRef, swipe)
                if (reverseRequestRef != null && reverseRequest != null && reverseRequest.exists() && reverseStatus == RequestStatus.PENDING) {
                    tx.update(reverseRequestRef, "status", RequestStatus.ACCEPTED)
                }
                if (!matchExists) tx.set(matchRef, matchMap(userId, targetUserId, score, now))
                if (!conversationExists) tx.set(conversationRef, conversationMap(userId, targetUserId, now))
                SwipeOutcome(matchCreated = true, conversationId = conversationRef.id)
            }.await()
        }

    override suspend fun undoLastSwipe(userId: String): AppResult<String> = cloudCall {
        val last = swipes()
            .whereEqualTo("fromUserId", userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(1)
            .get().await()
            .documents.firstOrNull()
            ?: fail("Chưa có lượt vuốt nào để hoàn tác")
        val swipeRef = last.reference
        db.runTransaction { tx ->
            val swipe = tx.get(swipeRef)
            if (!swipe.exists()) fail("Chưa có lượt vuốt nào để hoàn tác")
            val targetId = swipe.getString("toUserId") ?: fail("Dữ liệu lượt vuốt không hợp lệ")
            if (tx.get(matches().document(matchIdFor(userId, targetId))).exists()) {
                fail("Không thể hoàn tác sau khi đã ghép đôi")
            }
            val requestRef = requests().document(swipeRequestId(userId, targetId, swipe.getLong("createdAt") ?: 0L))
            val request = tx.get(requestRef)

            tx.delete(swipeRef)
            if (request.exists() && request.getString("status") == RequestStatus.PENDING) {
                tx.update(requestRef, "status", RequestStatus.CANCELLED)
            }
            targetId
        }.await()
    }

    override fun matches(userId: String): Flow<List<MatchItem>> = flow {
        val cache = UserCache(db)
        emitAll(
            matches().whereArrayContains("userIds", userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .asFlow<Match>()
                .map { found ->
                    val others = cache.resolve(found.mapNotNull { match -> match.userIds.firstOrNull { it != userId } })
                    found.mapNotNull { match ->
                        val otherId = match.userIds.firstOrNull { it != userId } ?: return@mapNotNull null
                        others[otherId]?.let { MatchItem(match, it, conversationIdFor(userId, otherId)) }
                    }
                }
        )
    }

    override fun receivedRequests(userId: String): Flow<List<MatchRequestItem>> =
        requestItems(requests().whereEqualTo("toUserId", userId)) { it.fromUserId }

    override fun sentRequests(userId: String): Flow<List<MatchRequestItem>> =
        requestItems(requests().whereEqualTo("fromUserId", userId)) { it.toUserId }

    private fun requestItems(query: Query, otherId: (MatchRequest) -> String): Flow<List<MatchRequestItem>> = flow {
        val cache = UserCache(db)
        emitAll(
            query.orderBy("createdAt", Query.Direction.DESCENDING)
                .asFlow<MatchRequest>()
                .map { found ->
                    val others = cache.resolve(found.map(otherId))
                    found.mapNotNull { request -> others[otherId(request)]?.let { MatchRequestItem(request, it) } }
                }
        )
    }

    override suspend fun acceptRequest(userId: String, requestId: String): AppResult<MatchItem> = cloudCall {
        val requestRef = requests().document(requestId)
        db.runTransaction { tx ->
            val snapshot = tx.get(requestRef)
            val request = snapshot.toObject(MatchRequest::class.java)
            if (!snapshot.exists() || request == null || request.toUserId != userId) fail("Không tìm thấy yêu cầu")
            if (request.status != RequestStatus.PENDING) fail("Yêu cầu đã được xử lý")
            val otherId = request.fromUserId
            val other = tx.get(users().document(otherId))
            val mySwipeRef = swipes().document("${userId}_$otherId")
            val mySwipeExists = tx.get(mySwipeRef).exists()
            val matchRef = matches().document(matchIdFor(userId, otherId))
            val matchSnapshot = tx.get(matchRef)
            val conversationRef = conversations().document(conversationIdFor(userId, otherId))
            val conversationExists = tx.get(conversationRef).exists()
            val otherUser = other.toUser() ?: fail("Không tìm thấy người dùng")
            val now = clock()

            tx.update(requestRef, "status", RequestStatus.ACCEPTED)
            if (!mySwipeExists) {
                tx.set(mySwipeRef, swipeMap(mySwipeRef.id, userId, otherId, SwipeAction.LIKE, now))
            }
            val match = if (matchSnapshot.exists()) {
                matchSnapshot.toObject(Match::class.java)!!
            } else {
                tx.set(matchRef, matchMap(userId, otherId, request.compatibilityScore, now, requestId = requestId))
                Match(
                    id = matchRef.id,
                    userIds = listOf(userId, otherId).sorted(),
                    compatibilityScore = request.compatibilityScore,
                    createdAt = now
                )
            }
            if (!conversationExists) tx.set(conversationRef, conversationMap(userId, otherId, now))
            MatchItem(match, otherUser, conversationRef.id)
        }.await()
    }

    override suspend fun declineRequest(userId: String, requestId: String): AppResult<Unit> =
        changePendingRequest(requestId, RequestStatus.DECLINED) { it.toUserId == userId }

    override suspend fun withdrawRequest(userId: String, requestId: String): AppResult<Unit> =
        changePendingRequest(requestId, RequestStatus.CANCELLED) { it.fromUserId == userId }

    private suspend fun changePendingRequest(
        requestId: String,
        newStatus: String,
        isAllowed: (MatchRequest) -> Boolean
    ): AppResult<Unit> = cloudCall {
        val ref = requests().document(requestId)
        db.runTransaction { tx ->
            val snapshot = tx.get(ref)
            val request = snapshot.toObject(MatchRequest::class.java)
            if (request == null || !isAllowed(request)) fail("Không tìm thấy yêu cầu")
            if (request.status != RequestStatus.PENDING) fail("Yêu cầu đã được xử lý")
            tx.update(ref, "status", newStatus)
            Unit
        }.await()
    }

    override suspend fun unmatch(userId: String, matchId: String): AppResult<Unit> = cloudCall {
        val ref: DocumentReference = matches().document(matchId)
        db.runTransaction { tx ->
            val match = tx.get(ref).toObject(Match::class.java)
            if (match == null || userId !in match.userIds) fail("Không tìm thấy kết nối")
            tx.delete(ref)
            Unit
        }.await()
    }

    private suspend fun scoreBetween(userA: String, userB: String): Int {
        val found = db.loadUsers(listOf(userA, userB))
        return compatibility(db.loadProfile(userA), db.loadProfile(userB), found[userA], found[userB])
            .overallScorePercent
    }

    private fun compatibility(
        profileA: LifestyleProfile,
        profileB: LifestyleProfile,
        userA: User?,
        userB: User?
    ): CompatibilityBreakdown = CompatibilityCalculator.calculate(
        profileA = profileA,
        profileB = profileB,
        genderA = userA?.gender ?: "any",
        genderB = userB?.gender ?: "any"
    )

    private companion object {
        const val CANDIDATE_POOL_LIMIT = 200L
    }
}
