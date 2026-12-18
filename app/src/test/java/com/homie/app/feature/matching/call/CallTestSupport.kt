package com.homie.app.feature.matching.call

import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.domain.AppResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import org.webrtc.EglBase
import org.webrtc.SurfaceViewRenderer

/** A log row as the Firestore transaction would write it. */
data class LogRow(val callId: String, val conversationId: String, val text: String)

/**
 * In-memory stand-in of the `calls` collection shared by two managers: it keeps the rules that matter for the state
 * machine (first terminal write wins, `from` status check, blocked pairs refused, one log row per call).
 */
class InMemoryCallRepository(private val clock: () -> Long) : CallRepository {
    /** Time a create takes to reach the server: two calls started inside it cross. */
    var createDelayMs = 0L

    /** Users whose device clock is behind the server by this much: their create returns a pending, skewed estimate. */
    val clockSkewMs = mutableMapOf<String, Long>()

    /** Callers whose create is never confirmed by the server (offline): their call snapshot stays pending. */
    val neverConfirmed = mutableSetOf<String>()
    private val unconfirmedCalls = mutableSetOf<String>()

    /** Makes the create throw instead of returning an error result. */
    var createThrows: Exception? = null
    override val isAvailable = true
    private val calls = MutableStateFlow<Map<String, Call>>(emptyMap())
    private val candidates = HashMap<String, Channel<IceCandidateData>>()
    private var counter = 0
    val log = mutableListOf<LogRow>()
    val blockedPairs = mutableSetOf<String>()
    val cancelledLogs get() = calls.value.values.filter { it.status == CallStatus.CANCELLED && it.logWritten }

    fun call(id: String): Call = calls.value.getValue(id)
    fun all(): List<Call> = calls.value.values.sortedBy { it.id }

    override suspend fun createCall(
        callerId: String, calleeId: String, conversationId: String, type: String, offerSdp: String, callerCameraOn: Boolean
    ): AppResult<Call> {
        if (createDelayMs > 0) kotlinx.coroutines.delay(createDelayMs)
        createThrows?.let { throw it }
        if (pairKeyOf(callerId, calleeId) in blockedPairs) return AppResult.Error("Bạn không có quyền thực hiện thao tác này")
        val call = Call(
            id = "c${++counter}", callerId = callerId, calleeId = calleeId, conversationId = conversationId, type = type,
            offerSdp = offerSdp, callerCameraOn = callerCameraOn, createdAt = clock()
        )
        calls.value += call.id to call
        if (callerId in neverConfirmed) unconfirmedCalls += call.id
        val skew = clockSkewMs[callerId] ?: 0L
        return AppResult.Success(if (skew == 0L) call else call.copy(createdAt = call.createdAt - skew, pendingWrite = true))
    }

    override fun observeCall(callId: String): Flow<Call?> =
        calls.map { map -> map[callId]?.let { if (callId in unconfirmedCalls) it.copy(pendingWrite = true) else it } }

    override fun observeIncomingRinging(uid: String): Flow<List<Call>> =
        calls.map { map -> map.values.filter { it.calleeId == uid && it.status == CallStatus.RINGING } }

    override suspend fun findRingingCall(callerId: String, calleeId: String): Call? =
        calls.value.values.firstOrNull { it.callerId == callerId && it.calleeId == calleeId && it.status == CallStatus.RINGING }

    override suspend fun accept(callId: String, answerSdp: String, calleeCameraOn: Boolean): AppResult<Unit> {
        val current = calls.value[callId] ?: return AppResult.Error("not found")
        if (current.status != CallStatus.RINGING) return AppResult.Error("not ringing")
        calls.value += callId to current.copy(
            status = CallStatus.ACCEPTED, answerSdp = answerSdp, calleeCameraOn = calleeCameraOn, answeredAt = clock()
        )
        return AppResult.Success(Unit)
    }

    override suspend fun finish(
        call: Call, status: String, from: Set<String>, endedBy: String, reason: CallEndReason, durationSec: Int, writeLog: Boolean
    ): AppResult<Boolean> {
        val current = calls.value[call.id] ?: return AppResult.Success(false)
        if (current.status !in from) return AppResult.Success(false)
        calls.value += call.id to current.copy(
            status = status, endedBy = endedBy, endReason = reason.stored, endedAt = clock(), durationSec = durationSec,
            logWritten = writeLog
        )
        if (writeLog) {
            log += LogRow(call.id, call.conversationId, callLogText(call.type, outcomeFor(status, accepted = current.status == CallStatus.ACCEPTED), durationSec))
        }
        return AppResult.Success(true)
    }

    override suspend fun setCameraOn(callId: String, role: CallRole, on: Boolean): AppResult<Unit> {
        val current = calls.value[callId] ?: return AppResult.Error("not found")
        calls.value += callId to if (role == CallRole.CALLER) current.copy(callerCameraOn = on) else current.copy(calleeCameraOn = on)
        return AppResult.Success(Unit)
    }

    private fun channel(callId: String, role: CallRole) = candidates.getOrPut("$callId/$role") { Channel(Channel.UNLIMITED) }

    override suspend fun addCandidate(callId: String, role: CallRole, candidate: IceCandidateData): AppResult<Unit> {
        channel(callId, role).trySend(candidate)
        return AppResult.Success(Unit)
    }

    override fun observeCandidates(callId: String, role: CallRole): Flow<IceCandidateData> = channel(callId, role).receiveAsFlow()
}

/** Engine without media: tests drive the ICE state and the network samples by hand. */
class FakeWebRtcEngine : WebRtcEngine {
    val ice = MutableStateFlow(IceState.NEW)
    override val iceState: StateFlow<IceState> = ice.asStateFlow()
    private val candidates = Channel<IceCandidateData>(Channel.UNLIMITED)
    override val localCandidates: Flow<IceCandidateData> = candidates.receiveAsFlow()
    override val eglBaseContext: EglBase.Context get() = error("no video in unit tests")

    var startedVideo: Boolean? = null
    var startedSpeaker: Boolean? = null
    var muted = false
    var cameraEnabled: Boolean? = null
    var speaker: Boolean? = null
    var flips = 0
    var closed = false
    var remoteAnswer: String? = null
    var failOffer = false
    var stats: NetworkSample? = NetworkSample(0.0, 40.0)
    val remoteCandidates = mutableListOf<IceCandidateData>()

    override fun start(video: Boolean, speaker: Boolean) { startedVideo = video; startedSpeaker = speaker }
    override suspend fun createOffer(): String = if (failOffer) throw IllegalStateException("no offer") else "offer"
    override suspend fun createAnswer(offerSdp: String): String = "answer-to-$offerSdp"
    override suspend fun setRemoteAnswer(sdp: String) { remoteAnswer = sdp }
    override suspend fun addRemoteCandidate(candidate: IceCandidateData) { remoteCandidates += candidate }
    override fun setMicMuted(muted: Boolean) { this.muted = muted }
    override fun setCameraEnabled(enabled: Boolean) { cameraEnabled = enabled }
    override fun flipCamera() { flips++ }
    override fun setSpeaker(on: Boolean) { speaker = on }
    override suspend fun sampleStats(): NetworkSample? = stats
    override fun attachRenderer(local: Boolean, view: SurfaceViewRenderer) = Unit
    override fun detachRenderer(local: Boolean, view: SurfaceViewRenderer) = Unit
    override fun close() { closed = true; ice.value = IceState.CLOSED }
}

class FakeSession(uid: String?) : SessionRepository {
    override val state = MutableStateFlow<SessionState>(if (uid == null) SessionState.SignedOut else SessionState.SignedIn(uid))
    override fun signOut() { state.value = SessionState.SignedOut }
}

class FakeForeground : CallForeground {
    var active = false
    var starts = 0
    var lastVideo: Boolean? = null
    override fun onCallActive(video: Boolean, peerName: String) { active = true; starts++; lastVideo = video }
    override fun onCallInactive() { active = false }
}

/** Records what the manager asks the alert to do; the manager, not any screen, owns the ringing. */
class FakeAlerter : CallAlerter {
    val rang = mutableListOf<CallSession>()
    var ringing = false
    var stops = 0
    override fun ring(session: CallSession) { rang += session; ringing = true }
    override fun stop() { ringing = false; stops++ }
}

/** `conv_a_b` conversation ids: the peer is the other uid. */
val testPeers = CallPeerDirectory { conversationId, me ->
    conversationId.removePrefix("conv_").split("_").firstOrNull { it != me }?.let { CallPeer(it, it.replaceFirstChar(Char::uppercase), true) }
}

fun convOf(a: String, b: String) = "conv_" + listOf(a, b).sorted().joinToString("_")
