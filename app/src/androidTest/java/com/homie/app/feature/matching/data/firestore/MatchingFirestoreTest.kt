package com.homie.app.feature.matching.data.firestore

import com.google.firebase.firestore.Source
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.AppointmentStatus
import com.homie.app.feature.matching.data.RequestStatus
import com.homie.app.feature.matching.data.ReviewRatings
import com.homie.app.feature.matching.data.SwipeAction
import com.homie.app.feature.matching.data.conversationIdFor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Repository behavior against the Auth + Firestore emulators of `demo-homie` (see docs/FIRESTORE_SCHEMA.md). */
class MatchingFirestoreTest {

    /** The rules reject a user who is not part of the record, before any app-level check can run. */
    private val DENIED = "Bạn không có quyền thực hiện thao tác này"

    private suspend fun matchCount(user: TestUser, other: TestUser) =
        user.db.collection("matches").whereArrayContains("userIds", user.uid).get().await()
            .documents.count { other.uid in (it.get("userIds") as List<*>) }

    private suspend fun conversationExists(user: TestUser, other: TestUser) =
        user.db.collection("conversations").document(conversationIdFor(user.uid, other.uid)).get().await().exists()

    /** A and B are matched through a mutual like; returns the conversation id. */
    private suspend fun matched(a: TestUser, b: TestUser): String {
        FirestoreMatchRepository(a.db).swipe(a.uid, b.uid, SwipeAction.LIKE).data()
        return FirestoreMatchRepository(b.db).swipe(b.uid, a.uid, SwipeAction.LIKE).data().conversationId!!
    }

    @Test
    fun mutualLike_createsOneMatchAndOneConversation() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        val repoA = FirestoreMatchRepository(a.db)
        val repoB = FirestoreMatchRepository(b.db)

        val first = repoA.swipe(a.uid, b.uid, SwipeAction.LIKE).data()
        assertFalse(first.matchCreated)
        assertEquals(0, matchCount(a, b))
        val sent = repoA.sentRequests(a.uid).await { it.isNotEmpty() }.single()
        assertEquals(RequestStatus.PENDING, sent.request.status)

        val second = repoB.swipe(b.uid, a.uid, SwipeAction.SUPER_LIKE).data()

        assertTrue(second.matchCreated)
        assertEquals(conversationIdFor(a.uid, b.uid), second.conversationId)
        assertEquals(1, matchCount(a, b))
        assertTrue(conversationExists(a, b))
        assertEquals(RequestStatus.ACCEPTED, repoB.receivedRequests(b.uid).first().single().request.status)
        assertEquals(b.uid, repoA.matches(a.uid).await { it.isNotEmpty() }.single().otherUser.uid)
        assertEquals(a.uid, repoB.matches(b.uid).await { it.isNotEmpty() }.single().otherUser.uid)
    }

    @Test
    fun simultaneousLikes_createExactlyOneMatchAndConversation() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")

        val outcomes = listOf(
            async { FirestoreMatchRepository(a.db).swipe(a.uid, b.uid, SwipeAction.LIKE) },
            async { FirestoreMatchRepository(b.db).swipe(b.uid, a.uid, SwipeAction.LIKE) }
        ).awaitAll().map { it.data() }

        assertTrue("one side must see the match", outcomes.any { it.matchCreated })
        assertEquals(1, matchCount(a, b))
        assertTrue(conversationExists(a, b))
    }

    @Test
    fun swipeTwiceOrOnYourself_isRejected() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        val repo = FirestoreMatchRepository(a.db)

        repo.swipe(a.uid, b.uid, SwipeAction.PASS).data()

        assertEquals("Bạn đã vuốt người này rồi", repo.swipe(a.uid, b.uid, SwipeAction.LIKE).errorMessage())
        assertEquals("Không thể tự vuốt chính mình", repo.swipe(a.uid, a.uid, SwipeAction.LIKE).errorMessage())
    }

    @Test
    fun candidates_excludeSwipedUsers_andUndoBringsThemBack() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        val repo = FirestoreMatchRepository(a.db)

        assertTrue(repo.candidates(a.uid).first().any { it.user.uid == b.uid })
        repo.swipe(a.uid, b.uid, SwipeAction.LIKE).data()
        assertFalse(repo.candidates(a.uid).await { c -> c.none { it.user.uid == b.uid } }.any { it.user.uid == b.uid })

        assertEquals(b.uid, repo.undoLastSwipe(a.uid).data())

        assertTrue(repo.candidates(a.uid).first().any { it.user.uid == b.uid })
        val request = FirestoreMatchRepository(b.db).receivedRequests(b.uid).first().single().request
        assertEquals(RequestStatus.CANCELLED, request.status)
    }

    @Test
    fun candidates_omitUsersWithAHiddenProfile() = runBlocking {
        val a = Emulator.signUp("a")
        val hidden = Emulator.signUp("hidden", visible = false)
        val shown = Emulator.signUp("shown")

        val candidates = FirestoreMatchRepository(a.db).candidates(a.uid).first()

        assertTrue(candidates.any { it.user.uid == shown.uid })
        assertFalse(candidates.any { it.user.uid == hidden.uid })
    }

    @Test
    fun outsiderCannotProbeWhetherAPairSwipedOrMatched() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        val outsider = Emulator.signUp("outsider")
        matched(a, b)

        for ((collection, id) in listOf(
            "swipes" to "${a.uid}_${b.uid}",
            "matches" to "match_${listOf(a.uid, b.uid).sorted().joinToString("_")}",
            "conversations" to conversationIdFor(a.uid, b.uid)
        )) {
            assertTrue(a.db.collection(collection).document(id).get().await().exists())
            assertEquals(DENIED, runCatching { outsider.db.collection(collection).document(id).get().await() }
                .exceptionOrNull()?.let { friendlyMessage(it) })
        }
        val nobody = Emulator.signUp("nobody")
        assertEquals(DENIED, runCatching { outsider.db.collection("swipes").document("${a.uid}_${nobody.uid}").get().await() }
            .exceptionOrNull()?.let { friendlyMessage(it) })
        assertFalse(a.db.collection("swipes").document("${a.uid}_${nobody.uid}").get().await().exists())
    }

    @Test
    fun undoAfterMatch_isRejected() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        matched(a, b)

        val result = FirestoreMatchRepository(b.db).undoLastSwipe(b.uid)

        assertEquals("Không thể hoàn tác sau khi đã ghép đôi", result.errorMessage())
        assertEquals(1, matchCount(a, b))
    }

    @Test
    fun acceptRequest_createsMatchAndConversation_andCannotBeRepeated() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        val repoB = FirestoreMatchRepository(b.db)
        // A request that did not come from a swipe: only the accepted request backs the match.
        val requestId = "req_manual_${a.uid}"
        a.db.collection("match_requests").document(requestId).set(
            requestMap(requestId, a.uid, b.uid, 75, System.currentTimeMillis())
        ).await()

        val item = repoB.acceptRequest(b.uid, requestId).data()

        assertEquals(a.uid, item.otherUser.uid)
        assertEquals(conversationIdFor(a.uid, b.uid), item.conversationId)
        assertEquals(1, matchCount(b, a))
        assertTrue(conversationExists(b, a))
        assertEquals(RequestStatus.ACCEPTED, repoB.receivedRequests(b.uid).first().single().request.status)
        assertEquals("Yêu cầu đã được xử lý", repoB.acceptRequest(b.uid, requestId).errorMessage())
        assertEquals("Không tìm thấy yêu cầu", FirestoreMatchRepository(a.db).acceptRequest(a.uid, requestId).errorMessage())
    }

    @Test
    fun declineWithdrawAndUnmatch() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        val c = Emulator.signUp("c")
        val repoA = FirestoreMatchRepository(a.db)
        val repoB = FirestoreMatchRepository(b.db)
        repoA.swipe(a.uid, b.uid, SwipeAction.LIKE).data()
        repoA.swipe(a.uid, c.uid, SwipeAction.LIKE).data()
        val toB = repoA.sentRequests(a.uid).await { it.size == 2 }.first { it.otherUser.uid == b.uid }.request
        val toC = repoA.sentRequests(a.uid).first().first { it.otherUser.uid == c.uid }.request

        assertEquals("Không tìm thấy yêu cầu", repoA.declineRequest(a.uid, toB.id).errorMessage())
        repoB.declineRequest(b.uid, toB.id).data()
        assertEquals("Yêu cầu đã được xử lý", repoA.withdrawRequest(a.uid, toB.id).errorMessage())
        repoA.withdrawRequest(a.uid, toC.id).data()

        val x = Emulator.signUp("x")
        val y = Emulator.signUp("y")
        matched(x, y)
        val matchId = FirestoreMatchRepository(x.db).matches(x.uid).await { it.isNotEmpty() }.single().match.id
        assertEquals(DENIED, FirestoreMatchRepository(c.db).unmatch(c.uid, matchId).errorMessage())
        FirestoreMatchRepository(y.db).unmatch(y.uid, matchId).data()
        assertEquals(0, matchCount(x, y))
    }

    @Test
    fun chat_sendReachesTheOtherUser_andOnlyTheSenderCanRecall() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        val conversationId = matched(a, b)
        val chatA = FirestoreChatRepository(a.db)
        val chatB = FirestoreChatRepository(b.db)

        val sent = chatA.send(conversationId, a.uid, "  Chào bạn  ").data()

        val seenByB = chatB.messages(conversationId).await { it.isNotEmpty() }.single()
        assertEquals("Chào bạn", seenByB.content)
        assertEquals(a.uid, seenByB.senderId)
        assertEquals(sent.id, seenByB.id)
        val info = chatB.conversation(conversationId, b.uid).await { it?.conversation?.lastMessage == "Chào bạn" }!!
        assertEquals(a.uid, info.otherUser?.uid)
        assertFalse(info.conversation.isGroup)

        assertEquals("Chỉ thu hồi được tin nhắn của bạn", chatB.recall(conversationId, sent.id, b.uid).errorMessage())
        chatA.recall(conversationId, sent.id, a.uid).data()
        val recalled = chatB.messages(conversationId).await { list -> list.any { it.isRecalled } }.single()
        assertTrue(recalled.isRecalled)
        assertEquals("", recalled.content)
        assertEquals("Tin nhắn không được để trống", chatA.send(conversationId, a.uid, "  ").errorMessage())
    }

    @Test
    fun chat_outsiderCannotReadOrSend() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        val outsider = Emulator.signUp("o")
        val conversationId = matched(a, b)

        assertTrue(runCatching { FirestoreChatRepository(outsider.db).conversation(conversationId, outsider.uid).first() }.isFailure)
        assertTrue(runCatching { FirestoreChatRepository(outsider.db).messages(conversationId).first() }.isFailure)
        assertTrue(FirestoreChatRepository(outsider.db).send(conversationId, outsider.uid, "hi") is AppResult.Error)
    }

    @Test
    fun getOrCreateConversation_createsOnlyForAMatch() = runBlocking {
        val a = Emulator.signUp("a")
        val b = Emulator.signUp("b")
        val chat = FirestoreChatRepository(a.db)

        assertEquals(conversationIdFor(a.uid, b.uid), chat.getOrCreateConversation(a.uid, b.uid))
        assertFalse(conversationExists(a, b))
        matched(a, b)
        assertEquals(conversationIdFor(a.uid, b.uid), chat.getOrCreateConversation(a.uid, b.uid))
        assertTrue(conversationExists(a, b))
    }

    @Test
    fun appointment_transitions() = runBlocking {
        val guest = Emulator.signUp("guest")
        val host = Emulator.signUp("host")
        val repoGuest = FirestoreAppointmentRepository(guest.db)
        val repoHost = FirestoreAppointmentRepository(host.db)
        val inOneDay = System.currentTimeMillis() + 86_400_000L

        assertEquals("Thời gian hẹn phải ở tương lai",
            repoGuest.create(guest.uid, host.uid, System.currentTimeMillis() - 1, "Q7", "").errorMessage())
        val created = repoGuest.create(guest.uid, host.uid, inOneDay, " Chung cư Sunrise ", "Mang CCCD").data()
        assertEquals(AppointmentStatus.PENDING, created.status)
        assertEquals(host.uid, created.hostUserId)

        val listedForHost = repoHost.appointments(host.uid).await { it.isNotEmpty() }.single()
        assertEquals(guest.uid, listedForHost.otherUser?.uid)
        assertEquals("Chung cư Sunrise", listedForHost.appointment.location)

        assertEquals("Chỉ người nhận lời hẹn mới xác nhận được", repoGuest.confirm(guest.uid, created.id).errorMessage())
        repoHost.confirm(host.uid, created.id).data()
        assertEquals("Lịch hẹn không ở trạng thái chờ", repoHost.confirm(host.uid, created.id).errorMessage())
        assertEquals("Vui lòng nhập ghi chú kết quả", repoGuest.complete(guest.uid, created.id, "  ").errorMessage())
        repoGuest.complete(guest.uid, created.id, "Phòng sạch").data()
        val done = repoGuest.appointments(guest.uid).await { l -> l.any { it.appointment.status == AppointmentStatus.COMPLETED } }
        assertEquals("Phòng sạch", done.single().appointment.outcomeNote)
        assertEquals("Không thể huỷ lịch hẹn này", repoGuest.cancel(guest.uid, created.id).errorMessage())

        val second = repoGuest.create(guest.uid, host.uid, inOneDay, "KTX", "").data()
        repoHost.cancel(host.uid, second.id).data()
        val outsider = Emulator.signUp("o")
        assertEquals(DENIED, FirestoreAppointmentRepository(outsider.db).cancel(outsider.uid, second.id).errorMessage())
    }

    @Test
    fun squad_createPinAndMoveVote() = runBlocking {
        val leader = Emulator.signUp("leader")
        val member = Emulator.signUp("member")
        val repoLeader = FirestoreSquadRepository(leader.db)
        val repoMember = FirestoreSquadRepository(member.db)

        assertEquals("Chọn ít nhất 1 thành viên", repoLeader.create(leader.uid, "Nhóm", emptyList()).errorMessage())
        val squad = repoLeader.create(leader.uid, " Nhóm Q7 ", listOf(member.uid)).data()
        assertEquals(listOf(leader.uid, member.uid), squad.memberIds)

        assertEquals("Tin đăng chưa được ghim", repoMember.vote(member.uid, squad.id, "l1").errorMessage())
        repoMember.pinListing(member.uid, squad.id, "l1").data()
        repoLeader.pinListing(leader.uid, squad.id, "l2").data()
        assertEquals("Tin đăng đã được ghim", repoLeader.pinListing(leader.uid, squad.id, "l1").errorMessage())

        repoMember.vote(member.uid, squad.id, "l1").data()
        repoMember.vote(member.uid, squad.id, "l2").data()
        val detail = repoLeader.squads(leader.uid)
            .await { it.singleOrNull()?.votesByListing == mapOf("l1" to 0, "l2" to 1) }.single()
        assertEquals(setOf("l1", "l2"), detail.squad.pinnedListingIds.toSet())
        assertEquals(2, detail.members.size)
        assertNull(detail.myVote)
        assertEquals("l2", repoMember.squads(member.uid).await { it.isNotEmpty() }.single().myVote)

        val outsider = Emulator.signUp("o")
        assertTrue(FirestoreSquadRepository(outsider.db).vote(outsider.uid, squad.id, "l1") is AppResult.Error)
    }

    @Test
    fun review_submitAndAverage() = runBlocking {
        val author = Emulator.signUp("author")
        val target = Emulator.signUp("target")
        val repo = FirestoreReviewRepository(author.db)

        assertEquals("Bạn không thể tự đánh giá chính mình",
            repo.submit(author.uid, author.uid, ReviewRatings(5, 5, 5, 5, 5), "").errorMessage())
        assertEquals("Mỗi tiêu chí phải từ 1 đến 5 sao",
            repo.submit(author.uid, target.uid, ReviewRatings(6, 5, 5, 5, 5), "").errorMessage())
        repo.submit(author.uid, target.uid, ReviewRatings(5, 4, 5, 3, 1), " Ổn ").data()

        val summary = FirestoreReviewRepository(target.db).received(target.uid).await { it.items.isNotEmpty() }
        assertEquals(3.6, summary.average!!, 0.0001)
        assertEquals("Ổn", summary.items.single().review.comment)
        assertEquals(author.uid, summary.items.single().author?.uid)
        assertNull(FirestoreReviewRepository(target.db).received(author.uid).first().average)
    }

    @Test
    fun review_secondReviewOfTheSameUserIsRejected() = runBlocking {
        val author = Emulator.signUp("author")
        val target = Emulator.signUp("target")
        val repo = FirestoreReviewRepository(author.db)

        val first = repo.submit(author.uid, target.uid, ReviewRatings(5, 5, 5, 5, 5), "Tốt").data()
        assertEquals("${author.uid}_${target.uid}", first.id)

        assertEquals("Bạn đã đánh giá người này rồi",
            repo.submit(author.uid, target.uid, ReviewRatings(1, 1, 1, 1, 1), "Spam").errorMessage())
        val summary = FirestoreReviewRepository(target.db).received(target.uid).await { it.items.isNotEmpty() }
        assertEquals(1, summary.items.size)
        assertEquals("Tốt", summary.items.single().review.comment)
    }

    @Test
    fun assistant_savesQuestionBeforeCall_replyAfter_andUsesHistory() = runBlocking {
        val user = Emulator.signUp("asker")
        val stored = user.db.collection("ai_chats").document(user.uid).collection("messages")
        var storedWhenCalled = -1
        var turnsSeen = emptyList<AiTurn>()
        val repo = FirebaseAiAssistantRepository(user.db, { turns ->
            storedWhenCalled = stored.get(Source.SERVER).await().size()
            turnsSeen = turns
            "Giá khoảng 3 triệu"
        })

        val reply = repo.ask(user.uid, " Quận 7 giá phòng bao nhiêu? ").data()

        assertFalse(repo.isDemo)
        assertEquals(1, storedWhenCalled)
        assertEquals(listOf(AiTurn("user", "Quận 7 giá phòng bao nhiêu?")), turnsSeen)
        assertEquals("assistant", reply.role)
        assertEquals(listOf("user", "assistant"), repo.history(user.uid).await { it.size == 2 }.map { it.role })

        repo.ask(user.uid, "Còn Quận 1?").data()
        assertEquals(listOf("user", "model", "user"), turnsSeen.map { it.role })
        assertEquals("Giá khoảng 3 triệu", turnsSeen[1].text)

        repo.clearHistory(user.uid)
        assertTrue(repo.history(user.uid).await { it.isEmpty() }.isEmpty())
    }

    @Test
    fun assistant_failureKeepsTheQuestionAndAddsNoReply() = runBlocking {
        val user = Emulator.signUp("asker")
        val failing = FirebaseAiAssistantRepository(user.db, { error("offline") })
        val blank = FirebaseAiAssistantRepository(user.db, { "   " })

        assertTrue(failing.ask(user.uid, "Xin chào").errorMessage().isNotBlank())
        assertTrue(blank.ask(user.uid, "Alo").errorMessage().isNotBlank())

        val history = failing.history(user.uid).await { it.size == 2 }
        assertEquals(listOf("user", "user"), history.map { it.role })
        assertTrue(failing.ask(user.uid, "  ").errorMessage().isNotBlank())
    }

    @Test
    fun assistant_historyIsPrivate() = runBlocking {
        val owner = Emulator.signUp("owner")
        val other = Emulator.signUp("other")
        FirebaseAiAssistantRepository(owner.db, { "ok" }).ask(owner.uid, "bí mật").data()

        val snooping = runCatching {
            other.db.collection("ai_chats").document(owner.uid).collection("messages").get().await()
        }
        assertTrue(snooping.isFailure)
    }
}
