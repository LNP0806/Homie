package com.homie.app.feature.matching.call

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallModelsTest {

    @Test
    fun callLogText_matchesTheSpecWording() {
        assertEquals("Cuộc gọi thoại · 3:12", callLogText(CallType.VOICE, CallOutcome.COMPLETED, 192))
        assertEquals("Cuộc gọi video · 0:05", callLogText(CallType.VIDEO, CallOutcome.COMPLETED, 5))
        assertEquals("Cuộc gọi video nhỡ", callLogText(CallType.VIDEO, CallOutcome.MISSED, 0))
        assertEquals("Cuộc gọi nhỡ", callLogText(CallType.VOICE, CallOutcome.MISSED, 0))
        assertEquals("Đã từ chối", callLogText(CallType.VIDEO, CallOutcome.DECLINED, 0))
        assertEquals("Máy bận", callLogText(CallType.VOICE, CallOutcome.BUSY, 0))
    }

    @Test
    fun outcomeFor_followsTheTerminalStatusAndDuration() {
        // An accepted call is completed even when it lasted under a second; only an unanswered one is missed.
        assertEquals(CallOutcome.COMPLETED, outcomeFor(CallStatus.ENDED, accepted = true))
        assertEquals(CallOutcome.MISSED, outcomeFor(CallStatus.ENDED, accepted = false))
        assertEquals(CallOutcome.MISSED, outcomeFor(CallStatus.MISSED, accepted = false))
        assertEquals(CallOutcome.DECLINED, outcomeFor(CallStatus.DECLINED, accepted = false))
        assertEquals(CallOutcome.BUSY, outcomeFor(CallStatus.BUSY, accepted = false))
    }

    @Test
    fun call_roundTripsThroughDocumentFields() {
        val call = Call(
            id = "c1", callerId = "b", calleeId = "a", conversationId = "conv_a_b", type = CallType.VIDEO,
            status = CallStatus.RINGING, offerSdp = "offer", callerCameraOn = true
        )
        val fields = call.toFields()
        assertEquals("a_b", fields["pairKey"])
        val back = callFromFields("c1", fields + ("createdAt" to Timestamp(10, 5_000_000)))
        assertEquals(call.copy(createdAt = 10_005), back)
    }

    @Test
    fun callFromFields_toleratesMissingFields() {
        val call = callFromFields("x", mapOf("callerId" to "a"))
        assertEquals(CallType.VOICE, call.type)
        assertEquals(CallStatus.RINGING, call.status)
        assertEquals(0L, call.createdAt)
    }

    @Test
    fun pairKey_isTheSameInBothDirections() {
        assertEquals(Call(callerId = "a", calleeId = "b").pairKey, Call(callerId = "b", calleeId = "a").pairKey)
    }

    @Test
    fun earlierCall_winsAndTheSmallerIdBreaksATie() {
        assertTrue(isEarlier(Call(id = "z", createdAt = 1), Call(id = "a", createdAt = 2)))
        assertTrue(isEarlier(Call(id = "a", createdAt = 5), Call(id = "b", createdAt = 5)))
        assertFalse(isEarlier(Call(id = "b", createdAt = 5), Call(id = "a", createdAt = 5)))
    }

    @Test
    fun candidate_roundTrips() {
        val c = IceCandidateData("0", 1, "candidate:1")
        assertEquals(c, candidateFromFields(c.toFields()))
        assertEquals(null, candidateFromFields(mapOf("sdpMid" to "0")))
    }

    @Test
    fun formatDuration_isMinutesAndTwoDigitSeconds() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("3:12", formatDuration(192))
        assertEquals("61:05", formatDuration(3665))
    }
}
