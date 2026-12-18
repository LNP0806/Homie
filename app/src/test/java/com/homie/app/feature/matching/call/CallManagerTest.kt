package com.homie.app.feature.matching.call

import com.homie.app.feature.matching.ui.endedText

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ALICE = "alice"
private const val BOB = "bob"
private const val CAROL = "carol"
private const val SERVER_TIME_WAIT_FOR_TEST = 5_000L

/** One user's device: manager + the engines it created. */
private class Device(
    val uid: String, val manager: CallManager, val engines: List<FakeWebRtcEngine>, val foreground: FakeForeground,
    val session: FakeSession, val alerter: FakeAlerter
) {
    val engine get() = engines.last()
    val state get() = manager.state.value
}

@OptIn(ExperimentalCoroutinesApi::class)
private class World(private val test: TestScope) {
    val repo = InMemoryCallRepository { test.currentTime }
    val safety = MutableSharedFlow<Boolean>()

    fun device(uid: String): Device {
        val engines = mutableListOf<FakeWebRtcEngine>()
        val foreground = FakeForeground()
        val session = FakeSession(uid)
        val alerter = FakeAlerter()
        val manager = CallManager(
            repo, { FakeWebRtcEngine().also { engines += it } }, session, testPeers,
            { _, _, _ -> safety }, foreground, alerter, test.backgroundScope, { test.currentTime }
        )
        manager.start()
        return Device(uid, manager, engines, foreground, session, alerter)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CallManagerTest {

    private fun world(block: suspend TestScope.(World) -> Unit) = runTest { block(World(this)) }

    private suspend fun TestScope.connect(caller: Device, callee: Device, video: Boolean = false, answerWithVideo: Boolean = video) {
        caller.manager.startCall(convOf(ALICE, BOB), callee.uid, if (video) CallType.VIDEO else CallType.VOICE)
        runCurrent()
        callee.manager.accept(answerWithVideo)
        runCurrent()
        caller.engine.ice.value = IceState.CONNECTED
        callee.engine.ice.value = IceState.CONNECTED
        runCurrent()
    }

    // ---- Outgoing call ----

    @Test
    fun outgoingCall_ringsTheCalleeAndShowsTheRingingScreen() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        assertEquals(StartCallResult.Started, alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE))
        runCurrent()
        val outgoing = alice.state as CallState.Outgoing
        assertTrue(outgoing.ringing)
        assertEquals("Bob", outgoing.session.peer.name)
        assertTrue(alice.foreground.active)
        val incoming = bob.state as CallState.Incoming
        assertEquals("Alice", incoming.session.peer.name)
        assertFalse(incoming.session.isVideo)
    }

    @Test
    fun noAnswerFor30Seconds_endsAsMissedWithOneLogRowAndClearsTheIncomingScreen() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VIDEO)
        runCurrent()
        advanceTimeBy(RING_WINDOW_MS + 100)
        runCurrent()
        val ended = alice.state as CallState.Ended
        assertEquals(CallEndReason.NoAnswer, ended.reason)
        assertEquals(CallState.Idle, bob.state)
        assertEquals(listOf("Cuộc gọi video nhỡ"), w.repo.log.map { it.text })
        assertTrue(alice.engine.closed)
        assertFalse(alice.foreground.active)
    }

    @Test
    fun doubleTap_createsExactlyOneCall() = world { w ->
        val alice = w.device(ALICE); w.device(BOB)
        val first = launch { alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE) }
        val second = launch { alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE) }
        first.join(); second.join()
        runCurrent()
        assertEquals(1, w.repo.all().size)
        assertEquals(1, alice.engines.size)
    }

    @Test
    fun declined_showsDeclinedToTheCallerAndWritesOneRow() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        bob.manager.decline()
        runCurrent()
        assertEquals(CallEndReason.Declined, (alice.state as CallState.Ended).reason)
        assertEquals(CallState.Idle, bob.state)
        assertEquals(listOf("Đã từ chối"), w.repo.log.map { it.text })
    }

    @Test
    fun blockedCaller_isRefusedByTheServerAndSeesCouldNotConnect() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        w.repo.blockedPairs += pairKeyOf(ALICE, BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        assertEquals(CallEndReason.Unreachable, (alice.state as CallState.Ended).reason)
        val ended = alice.state as CallState.Ended
        assertEquals("Không liên lạc được", endedText(ended.reason, ended.durationSec))
        assertEquals(CallState.Idle, bob.state)
        assertTrue(w.repo.all().isEmpty())
        assertTrue(alice.engine.closed)
    }

    @Test
    fun fakeMode_neverCreatesOrSimulatesACall() = runTest {
        val manager = CallManager(
            FakeCallRepository(), { error("no engine") }, FakeSession(ALICE), testPeers, { _, _, _ -> MutableSharedFlow() },
            FakeForeground(), FakeAlerter(), backgroundScope, { currentTime }
        )
        val result = manager.startCall(convOf(ALICE, BOB), BOB, CallType.VIDEO)
        assertEquals(StartCallResult.Failed(CALLS_NEED_SERVER_MESSAGE), result)
        assertEquals(CallState.Idle, manager.state.value)
    }

    // ---- Incoming call ----

    @Test
    fun answerVideoCallByVoice_keepsTheCalleeCameraOffAndTheCallerSeesNoRemoteVideo() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob, video = true, answerWithVideo = false)
        assertEquals(false, bob.engine.startedVideo)
        assertEquals(true, alice.engine.startedVideo)
        assertFalse(bob.manager.controls.value.hasLocalCamera)
        assertFalse(alice.manager.controls.value.remoteCameraOn)
        assertTrue(alice.state is CallState.Connected)
    }

    @Test
    fun answerVideoCallWithVideo_showsTheRemoteCameraToTheCaller() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob, video = true)
        assertTrue(bob.manager.controls.value.hasLocalCamera)
        assertTrue(alice.manager.controls.value.remoteCameraOn)
        assertTrue(bob.manager.controls.value.remoteCameraOn)
        assertEquals(true, alice.engine.startedSpeaker)
    }

    @Test
    fun voiceCallStartsOnTheEarpieceAndVideoOnTheSpeaker() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob, video = false)
        assertEquals(false, alice.engine.startedSpeaker)
        assertEquals(false, bob.engine.startedSpeaker)
        assertFalse(alice.manager.controls.value.speakerOn)
    }

    @Test
    fun callToSomeoneInACall_isAnsweredBusyWithoutRingingAndLogged() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB); val carol = w.device(CAROL)
        connect(alice, bob)
        carol.manager.startCall(convOf(BOB, CAROL), BOB, CallType.VOICE)
        runCurrent()
        assertTrue(bob.state is CallState.Connected)
        assertEquals(CallEndReason.Busy, (carol.state as CallState.Ended).reason)
        assertEquals(listOf("Máy bận"), w.repo.log.map { it.text })
    }

    @Test
    fun answerFailsWhenTheCallerAlreadyGaveUp_andCalleeReturnsToIdle() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        alice.manager.hangUp()
        runCurrent()
        bob.manager.accept(false)
        runCurrent()
        assertEquals(CallState.Idle, bob.state)
        assertEquals(CallState.Idle, alice.state)
    }

    // ---- In-call controls, hang up and the single log row ----

    @Test
    fun hangUpAfter3m12s_endsBothSidesWith192SecondsAndOneRow() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob)
        advanceTimeBy(192_000)
        runCurrent()
        alice.manager.hangUp()
        runCurrent()
        assertEquals(192, (alice.state as CallState.Ended).durationSec)
        assertEquals(192, (bob.state as CallState.Ended).durationSec)
        assertEquals(CallEndReason.HungUp, (bob.state as CallState.Ended).reason)
        assertEquals(listOf("Cuộc gọi thoại · 3:12"), w.repo.log.map { it.text })
        assertTrue(alice.engine.closed && bob.engine.closed)
    }

    @Test
    fun simultaneousHangUp_writesASingleLogRowAndBothSeeTheSameDuration() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob)
        advanceTimeBy(192_000)
        runCurrent()
        val a = launch { alice.manager.hangUp() }
        val b = launch { bob.manager.hangUp() }
        a.join(); b.join()
        runCurrent()
        assertEquals(1, w.repo.log.size)
        assertEquals("Cuộc gọi thoại · 3:12", w.repo.log.single().text)
        assertEquals(192, (alice.state as CallState.Ended).durationSec)
        assertEquals(192, (bob.state as CallState.Ended).durationSec)
    }

    @Test
    fun hangUpWhileRinging_cancelsTheCallAndLeavesNoEndedScreen() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        alice.manager.hangUp()
        runCurrent()
        assertEquals(CallState.Idle, alice.state)
        assertEquals(CallState.Idle, bob.state)
        assertEquals(listOf("Cuộc gọi nhỡ"), w.repo.log.map { it.text })
    }

    @Test
    fun muteSpeakerCameraAndFlip_reachTheEngineAndTheCameraFlagReachesThePeer() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob, video = true)
        alice.manager.toggleMute(); alice.manager.toggleSpeaker(); alice.manager.toggleCamera(); alice.manager.flipCamera()
        runCurrent()
        assertTrue(alice.engine.muted)
        assertEquals(false, alice.engine.speaker)
        assertEquals(false, alice.engine.cameraEnabled)
        assertEquals(1, alice.engine.flips)
        assertFalse(bob.manager.controls.value.remoteCameraOn)
        alice.manager.toggleCamera()
        runCurrent()
        assertTrue(bob.manager.controls.value.remoteCameraOn)
    }

    @Test
    fun connectedCall_showsTheConnectedStateOnlyAfterIceConnects() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        bob.manager.accept(false)
        runCurrent()
        assertTrue(alice.state is CallState.Connecting)
        assertTrue(bob.state is CallState.Connecting)
        assertEquals("answer-to-offer", alice.engine.remoteAnswer)
        alice.engine.ice.value = IceState.CONNECTED
        runCurrent()
        assertTrue(alice.state is CallState.Connected)
    }

    // ---- Simultaneous calls ----

    @Test
    fun crossedCalls_keepTheEarlierOneCancelTheOtherWithoutALogRow() = world { w ->
        w.repo.createDelayMs = 50
        val alice = w.device(ALICE); val bob = w.device(BOB)
        val a = launch { alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VIDEO) }
        val b = launch { bob.manager.startCall(convOf(ALICE, BOB), ALICE, CallType.VIDEO) }
        a.join(); b.join()
        runCurrent()
        advanceTimeBy(200)
        runCurrent()
        val calls = w.repo.all()
        assertEquals(2, calls.size)
        val survivor = calls.single { it.status == CallStatus.RINGING }
        val cancelled = calls.single { it.status == CallStatus.CANCELLED }
        assertTrue(isEarlier(survivor, cancelled))
        assertFalse(cancelled.logWritten)
        assertTrue(w.repo.log.isEmpty())
        // The caller of the later call now sees the surviving call as incoming; the other keeps ringing.
        val (survivorCaller, other) = if (survivor.callerId == ALICE) alice to bob else bob to alice
        assertTrue(survivorCaller.state is CallState.Outgoing)
        val incoming = other.state as CallState.Incoming
        assertEquals(survivor.id, incoming.session.callId)
        // The cancelled call produces no ended screen and no second incoming call.
        other.manager.accept(true)
        runCurrent()
        assertTrue(other.state is CallState.Connecting)
    }

    @Test
    fun crossedCalls_usingServerTimeNotTheDeviceClock() = world { w ->
        w.repo.createDelayMs = 50
        // Bob's phone runs 5 s behind, so his local estimate would look earlier than Alice's call.
        w.repo.clockSkewMs[BOB] = 5_000
        val alice = w.device(ALICE); val bob = w.device(BOB)
        val a = launch { alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE) }
        advanceTimeBy(10)
        val b = launch { bob.manager.startCall(convOf(ALICE, BOB), ALICE, CallType.VOICE) }
        a.join(); b.join()
        advanceTimeBy(300)
        runCurrent()
        val (first, second) = w.repo.all().sortedBy { it.createdAt }
        assertEquals(ALICE, first.callerId)
        assertEquals(CallStatus.RINGING, first.status)
        assertEquals(CallStatus.CANCELLED, second.status)
        assertTrue(alice.state is CallState.Outgoing)
        assertEquals(first.id, (bob.state as CallState.Incoming).session.callId)
        assertTrue(w.repo.log.isEmpty())
    }

    // ---- Network problems ----

    @Test
    fun lostConnection_countsDownTenSecondsThenEndsAsLostOnBothSides() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob)
        advanceTimeBy(42_000)
        runCurrent()
        alice.engine.ice.value = IceState.DISCONNECTED
        runCurrent()
        assertEquals(RECONNECT_WINDOW_SEC, alice.manager.controls.value.reconnectSecondsLeft)
        advanceTimeBy(3_100)
        assertEquals(RECONNECT_WINDOW_SEC - 3, alice.manager.controls.value.reconnectSecondsLeft)
        advanceTimeBy(8_000)
        runCurrent()
        assertEquals(CallEndReason.Lost, (alice.state as CallState.Ended).reason)
        assertEquals(CallEndReason.Lost, (bob.state as CallState.Ended).reason)
        assertEquals(1, w.repo.log.size)
        assertEquals("Cuộc gọi thoại · 0:52", w.repo.log.single().text)
    }

    @Test
    fun connectionRestoredInsideTheWindow_keepsTheCall() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob)
        alice.engine.ice.value = IceState.DISCONNECTED
        runCurrent()
        advanceTimeBy(6_000)
        alice.engine.ice.value = IceState.CONNECTED
        runCurrent()
        advanceTimeBy(20_000)
        runCurrent()
        assertTrue(alice.state is CallState.Connected)
        assertNull(alice.manager.controls.value.reconnectSecondsLeft)
    }

    @Test
    fun iceFailureDuringACall_endsAsLostImmediately() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob)
        alice.engine.ice.value = IceState.FAILED
        runCurrent()
        assertEquals(CallEndReason.Lost, (alice.state as CallState.Ended).reason)
        assertEquals(CallEndReason.Lost, (bob.state as CallState.Ended).reason)
    }

    @Test
    fun peersThatNeverConnect_endAsUnreachableAfterTheWindow() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        bob.manager.accept(false)
        runCurrent()
        advanceTimeBy(CONNECT_WINDOW_MS + 100)
        runCurrent()
        assertEquals(CallEndReason.Unreachable, (alice.state as CallState.Ended).reason)
        assertEquals(CallEndReason.Unreachable, (bob.state as CallState.Ended).reason)
        assertEquals(1, w.repo.log.size)
    }

    @Test
    fun weakNetwork_isFlaggedFromPacketLossOrRoundTripAndClears() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob)
        alice.engine.stats = NetworkSample(packetLossPercent = 15.0, roundTripMs = 100.0)
        advanceTimeBy(STATS_INTERVAL_MS + 100)
        assertTrue(alice.manager.controls.value.weakNetwork)
        alice.engine.stats = NetworkSample(packetLossPercent = 0.0, roundTripMs = 900.0)
        advanceTimeBy(STATS_INTERVAL_MS)
        assertTrue(alice.manager.controls.value.weakNetwork)
        alice.engine.stats = NetworkSample(packetLossPercent = 1.0, roundTripMs = 80.0)
        advanceTimeBy(STATS_INTERVAL_MS)
        assertFalse(alice.manager.controls.value.weakNetwork)
        assertTrue(alice.state is CallState.Connected)
    }

    // ---- Safety ----

    @Test
    fun blockOrUnmatchDuringACall_endsItOnBothDevices() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob)
        w.safety.emit(true)
        runCurrent()
        assertEquals(CallEndReason.Blocked, (alice.state as CallState.Ended).reason)
        assertEquals(CallEndReason.Blocked, (bob.state as CallState.Ended).reason)
        assertEquals(1, w.repo.log.size)
    }

    @Test
    fun signOut_duringAnActiveCall_endsItForThePeerBeforeDroppingTheState() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob)
        alice.session.signOut()
        runCurrent()
        assertEquals(CallState.Idle, alice.state)
        assertTrue(alice.engine.closed)
        assertFalse(alice.foreground.active)
        assertEquals(CallStatus.ENDED, w.repo.all().single().status)
        assertEquals(ALICE, w.repo.all().single().endedBy)
        assertEquals(1, w.repo.log.size)
        assertTrue(bob.state is CallState.Ended)
    }

    @Test
    fun signOut_whileOutgoing_cancelsTheCallAndWhileIncoming_declinesIt() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        bob.session.signOut()
        runCurrent()
        assertEquals(CallState.Idle, bob.state)
        assertEquals(CallStatus.DECLINED, w.repo.all().single().status)
        assertEquals(BOB, w.repo.all().single().endedBy)
        assertTrue(alice.state is CallState.Ended)
    }

    @Test
    fun signOut_ringingOutgoing_endsTheCallItPlaced() = world { w ->
        val alice = w.device(ALICE)
        w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        alice.session.signOut()
        runCurrent()
        assertEquals(CallState.Idle, alice.state)
        assertTrue(alice.engine.closed)
        assertFalse(alice.foreground.active)
        assertEquals(CallStatus.MISSED, w.repo.all().single().status)
    }

    // ---- Incoming alert (owned by the manager, not by a screen) ----

    @Test
    fun incomingCall_ringsOnceThroughTheManagerAndStopsOnEveryWayOut() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VIDEO)
        runCurrent()
        assertEquals(1, bob.alerter.rang.size)
        assertEquals("Alice", bob.alerter.rang.single().peer.name)
        assertTrue(bob.alerter.ringing)
        bob.manager.accept(true)
        runCurrent()
        assertFalse(bob.alerter.ringing)
        assertEquals(1, bob.alerter.rang.size)
    }

    @Test
    fun incomingAlert_stopsWhenDeclinedCancelledOrTimedOut() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        bob.manager.decline()
        runCurrent()
        assertFalse(bob.alerter.ringing)

        alice.manager.dismiss()
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        assertTrue(bob.alerter.ringing)
        alice.manager.hangUp()
        runCurrent()
        assertFalse(bob.alerter.ringing)

        alice.manager.dismiss()
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        assertTrue(bob.alerter.ringing)
        advanceTimeBy(RING_WINDOW_MS + 100)
        runCurrent()
        assertFalse(bob.alerter.ringing)
    }

    @Test
    fun answerRequest_isKeptOnlyWhileACallIsIncoming() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        bob.manager.requestAnswer()
        assertFalse(bob.manager.answerRequested.value)
        alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        runCurrent()
        bob.manager.requestAnswer()
        assertTrue(bob.manager.answerRequested.value)
        bob.manager.decline()
        runCurrent()
        assertFalse(bob.manager.answerRequested.value)
    }

    // ---- Fake mode ----

    @Test
    fun fakeMode_refusesWithTheServerMessageBeforeAnythingElse() = runTest {
        val manager = CallManager(
            FakeCallRepository(), { FakeWebRtcEngine() }, FakeSession(ALICE), testPeers, { _, _, _ -> kotlinx.coroutines.flow.emptyFlow() },
            FakeForeground(), FakeAlerter(), backgroundScope, { currentTime }
        )
        assertFalse(manager.callsAvailable)
        assertEquals(StartCallResult.Failed(CALLS_NEED_SERVER_MESSAGE), manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE))
        assertEquals(CallState.Idle, manager.state.value)
    }

    // ---- Starting a call: own scope, no leaks ----

    @Test
    fun startCall_cancelledByTheCallerScope_stillEndsInAConsistentState() = world { w ->
        w.repo.createDelayMs = 50
        val alice = w.device(ALICE); w.device(BOB)
        val job = launch { alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE) }
        advanceTimeBy(10)
        job.cancel()
        advanceTimeBy(500)
        runCurrent()
        // The manager finished what it started: a real ringing call with a live engine, not a stuck draft.
        val outgoing = alice.state as CallState.Outgoing
        assertTrue(outgoing.ringing)
        assertFalse(alice.engine.closed)
        assertEquals(1, w.repo.all().size)
        alice.manager.hangUp()
        runCurrent()
        assertTrue(alice.engine.closed)
    }

    @Test
    fun startCall_whenTheOfferFails_closesTheEngineAndResets() = world { w ->
        val alice = w.device(ALICE); w.device(BOB)
        var created: FakeWebRtcEngine? = null
        val failing = CallManager(
            w.repo, { FakeWebRtcEngine().also { it.failOffer = true; created = it } }, FakeSession(ALICE), testPeers,
            { _, _, _ -> w.safety }, FakeForeground(), FakeAlerter(), backgroundScope, { currentTime }
        )
        val result = failing.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        assertTrue(result is StartCallResult.Failed)
        assertEquals(CallState.Idle, failing.state.value)
        assertTrue(created!!.closed)
        assertTrue(w.repo.all().isEmpty())
        assertTrue(alice.state is CallState.Idle)
    }

    @Test
    fun startCall_whenTheRepositoryThrows_closesTheEngineAndResets() = world { w ->
        val alice = w.device(ALICE)
        w.repo.createThrows = IllegalStateException("boom")
        val result = alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE)
        assertTrue(result is StartCallResult.Failed)
        assertEquals(CallState.Idle, alice.state)
        assertTrue(alice.engine.closed)
        assertFalse(alice.foreground.active)
        // and the next attempt is not blocked by a leftover "starting" flag
        w.repo.createThrows = null
        assertEquals(StartCallResult.Started, alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE))
        runCurrent()
        assertTrue((alice.state as CallState.Outgoing).ringing)
    }

    // ---- Crossed calls without a server timestamp ----

    @Test
    fun crossedCalls_whenTheServerTimeNeverArrives_theSmallerCallIdWinsOnBothSides() = world { w ->
        w.repo.createDelayMs = 50
        w.repo.neverConfirmed += setOf(ALICE, BOB)
        val alice = w.device(ALICE); val bob = w.device(BOB)
        val a = launch { alice.manager.startCall(convOf(ALICE, BOB), BOB, CallType.VOICE) }
        advanceTimeBy(10)
        val b = launch { bob.manager.startCall(convOf(ALICE, BOB), ALICE, CallType.VOICE) }
        a.join(); b.join()
        advanceTimeBy(SERVER_TIME_WAIT_FOR_TEST + 500)
        runCurrent()
        val (first, second) = w.repo.all().sortedBy { it.id }
        assertEquals(CallStatus.RINGING, first.status)
        assertEquals(CallStatus.CANCELLED, second.status)
        assertEquals(1, w.repo.all().count { it.status == CallStatus.RINGING })
        assertTrue(w.repo.log.isEmpty())
    }

    // ---- Controls and the call-log row ----

    @Test
    fun acceptedCallHungUpAtOnce_isLoggedAsCompletedWithZeroDuration() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob)
        alice.manager.hangUp()
        runCurrent()
        assertEquals(listOf("Cuộc gọi thoại · 0:00"), w.repo.log.map { it.text })
    }

    @Test
    fun cameraToggle_updatesTheForegroundServiceTypeAndQuickTogglesDoNotGetLost() = world { w ->
        val alice = w.device(ALICE); val bob = w.device(BOB)
        connect(alice, bob, video = true)
        assertEquals(true, alice.foreground.lastVideo)
        alice.manager.toggleCamera()
        runCurrent()
        assertEquals(false, alice.foreground.lastVideo)
        alice.manager.toggleCamera()
        alice.manager.toggleCamera()
        alice.manager.toggleMute()
        alice.manager.toggleMute()
        runCurrent()
        assertEquals(false, alice.foreground.lastVideo)
        assertFalse(alice.manager.controls.value.muted)
        assertFalse(alice.manager.controls.value.cameraOn)
    }
}
