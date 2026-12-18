package com.homie.app.feature.matching.data.firestore

import com.homie.app.feature.matching.data.conversationIdFor
import org.junit.Assert.assertEquals
import org.junit.Test

class FirestoreIdsTest {

    @Test
    fun matchId_isTheSameWhicheverOrderAndSorted() {
        assertEquals("match_a_b", matchIdFor("b", "a"))
        assertEquals(matchIdFor("a", "b"), matchIdFor("b", "a"))
    }

    @Test
    fun matchAndConversationIds_shareTheSortedPair() {
        assertEquals("conv_a_b", conversationIdFor("b", "a"))
        assertEquals("match_a_b".removePrefix("match_"), conversationIdFor("b", "a").removePrefix("conv_"))
    }

    @Test
    fun swipeRequestId_isDerivedFromSenderTargetAndSwipeTime() {
        assertEquals("req_a_b_42", swipeRequestId("a", "b", 42L))
    }

    @Test
    fun matchMap_storesSortedUserIdsAndOptionalRequestId() {
        val withoutRequest = matchMap("b", "a", 80, 1L)
        assertEquals(listOf("a", "b"), withoutRequest["userIds"])
        assertEquals(false, withoutRequest.containsKey("requestId"))
        assertEquals("r1", matchMap("b", "a", 80, 1L, requestId = "r1")["requestId"])
    }
}
