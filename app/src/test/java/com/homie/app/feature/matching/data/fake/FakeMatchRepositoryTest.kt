package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.RequestStatus
import com.homie.app.feature.matching.data.SwipeAction
import com.homie.app.feature.matching.data.conversationIdFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeMatchRepositoryTest {

    private val chat = FakeChatRepository()
    private val repo = FakeMatchRepository(chat)
    private val me = DEMO_USER_ID

    @Test
    fun candidates_excludeSelfSwipedAndMatched_sortedByCompatibility() = runBlocking {
        val candidates = repo.candidates(me).first()
        val ids = candidates.map { it.user.uid }

        assertFalse(me in ids)
        assertFalse("demo_an" in ids) // already swiped
        assertFalse("demo_huy" in ids) // already matched
        assertTrue(candidates.isNotEmpty())
        assertEquals(candidates.map { it.compatibilityPercent }.sortedDescending(), candidates.map { it.compatibilityPercent })
        assertTrue(candidates.all { it.sharedCriteria.size <= 3 && it.sharedCriteria.isNotEmpty() })
    }

    @Test
    fun candidates_afterSwipe_removesThatCandidateAndNextBecomesFirst() = runBlocking {
        val first = repo.candidates(me).first()
        repo.swipe(me, first[0].user.uid, SwipeAction.PASS)

        val after = repo.candidates(me).first()

        assertEquals(first.drop(1).map { it.user.uid }, after.map { it.user.uid })
    }

    @Test
    fun candidates_emptyWhenEveryoneSwiped() = runBlocking {
        repo.candidates(me).first().forEach { repo.swipe(me, it.user.uid, SwipeAction.PASS) }

        assertTrue(repo.candidates(me).first().isEmpty())
    }

    @Test
    fun swipe_mutualLike_createsMatchAndConversation() = runBlocking {
        val outcome = (repo.swipe(me, "demo_linh", SwipeAction.LIKE) as AppResult.Success).data

        assertTrue(outcome.matchCreated)
        assertEquals(conversationIdFor(me, "demo_linh"), outcome.conversationId)
        assertTrue(repo.matches(me).first().any { it.otherUser.uid == "demo_linh" })
        assertTrue(chat.conversation(outcome.conversationId!!, me).first() != null)
        // the pending request linh sent is now accepted
        val received = repo.receivedRequests(me).first().first { it.otherUser.uid == "demo_linh" }
        assertEquals(RequestStatus.ACCEPTED, received.request.status)
    }

    @Test
    fun swipe_superLikeOnSomeoneWhoLiked_alsoMatches() = runBlocking {
        val outcome = (repo.swipe(me, "demo_vy", SwipeAction.SUPER_LIKE) as AppResult.Success).data

        assertTrue(outcome.matchCreated)
    }

    @Test
    fun swipe_likeWithoutReverseLike_createsPendingSentRequestOnly() = runBlocking {
        val outcome = (repo.swipe(me, "demo_minh", SwipeAction.LIKE) as AppResult.Success).data

        assertFalse(outcome.matchCreated)
        assertTrue(repo.sentRequests(me).first().any {
            it.otherUser.uid == "demo_minh" && it.request.status == RequestStatus.PENDING
        })
        assertFalse(repo.matches(me).first().any { it.otherUser.uid == "demo_minh" })
    }

    @Test
    fun swipe_pass_isRecordedWithoutRequest() = runBlocking {
        val sentBefore = repo.sentRequests(me).first().size

        repo.swipe(me, "demo_minh", SwipeAction.PASS)

        assertEquals(sentBefore, repo.sentRequests(me).first().size)
        assertTrue(repo.swipe(me, "demo_minh", SwipeAction.LIKE) is AppResult.Error)
    }

    @Test
    fun swipe_rejectsSelfAndUnknownAction() = runBlocking {
        assertTrue(repo.swipe(me, me, SwipeAction.LIKE) is AppResult.Error)
        assertTrue(repo.swipe(me, "demo_minh", "wave") is AppResult.Error)
    }

    @Test
    fun undo_removesSwipe_soCandidateReturnsFirst() = runBlocking {
        val best = repo.candidates(me).first()[0]
        repo.swipe(me, best.user.uid, SwipeAction.PASS)

        val undone = repo.undoLastSwipe(me)

        assertEquals(AppResult.Success(best.user.uid), undone)
        assertEquals(best.user.uid, repo.candidates(me).first()[0].user.uid)
    }

    @Test
    fun undo_removesPendingRequestCreatedByTheLike() = runBlocking {
        repo.swipe(me, "demo_minh", SwipeAction.LIKE)

        repo.undoLastSwipe(me)

        assertFalse(repo.sentRequests(me).first().any { it.otherUser.uid == "demo_minh" })
    }

    @Test
    fun undo_afterMatch_isRejected() = runBlocking {
        repo.swipe(me, "demo_linh", SwipeAction.LIKE)

        assertTrue(repo.undoLastSwipe(me) is AppResult.Error)
        assertTrue(repo.matches(me).first().any { it.otherUser.uid == "demo_linh" })
    }

    @Test
    fun acceptRequest_marksAcceptedAndAddsToMatched() = runBlocking {
        val request = repo.receivedRequests(me).first().first { it.otherUser.uid == "demo_linh" }.request

        val result = repo.acceptRequest(me, request.id)

        assertTrue(result is AppResult.Success)
        assertEquals(
            RequestStatus.ACCEPTED,
            repo.receivedRequests(me).first().first { it.request.id == request.id }.request.status
        )
        assertTrue(repo.matches(me).first().any { it.otherUser.uid == "demo_linh" })
        assertFalse(repo.candidates(me).first().any { it.user.uid == "demo_linh" })
    }

    @Test
    fun acceptRequest_cannotAcceptTwiceOrOthersRequest() = runBlocking {
        val request = repo.receivedRequests(me).first().first().request
        repo.acceptRequest(me, request.id)

        assertTrue(repo.acceptRequest(me, request.id) is AppResult.Error)
        // the request I sent is not mine to accept
        val sent = repo.sentRequests(me).first().first().request
        assertTrue(repo.acceptRequest(me, sent.id) is AppResult.Error)
    }

    @Test
    fun declineRequest_marksDeclinedAndDoesNotMatch() = runBlocking {
        val request = repo.receivedRequests(me).first().first { it.otherUser.uid == "demo_vy" }.request

        assertTrue(repo.declineRequest(me, request.id) is AppResult.Success)

        assertEquals(
            RequestStatus.DECLINED,
            repo.receivedRequests(me).first().first { it.request.id == request.id }.request.status
        )
        assertFalse(repo.matches(me).first().any { it.otherUser.uid == "demo_vy" })
    }

    @Test
    fun withdrawRequest_cancelsOwnSentRequestOnly() = runBlocking {
        val sent = repo.sentRequests(me).first().first { it.otherUser.uid == "demo_an" }.request

        assertTrue(repo.withdrawRequest("demo_linh", sent.id) is AppResult.Error)
        assertTrue(repo.withdrawRequest(me, sent.id) is AppResult.Success)
        assertEquals(
            RequestStatus.CANCELLED,
            repo.sentRequests(me).first().first { it.request.id == sent.id }.request.status
        )
    }

    @Test
    fun unmatch_removesFromMatched() = runBlocking {
        val match = repo.matches(me).first().first { it.otherUser.uid == "demo_huy" }

        assertTrue(repo.unmatch(me, match.match.id) is AppResult.Success)

        assertFalse(repo.matches(me).first().any { it.otherUser.uid == "demo_huy" })
        assertTrue(repo.unmatch(me, match.match.id) is AppResult.Error)
    }
}
