package com.homie.app.feature.matching.call

import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.di.ApplicationScope
import com.homie.app.core.domain.AppResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.ContinuationInterceptor

/** The other person of a call, as shown on the call screens. */
data class CallPeer(val uid: String, val name: String, val verified: Boolean)

fun interface CallPeerDirectory {
    suspend fun peer(conversationId: String, myUid: String): CallPeer?
}

/** Emits true once the pair can no longer call: [myUid] blocked the peer or the match is gone. */
fun interface CallSafetyWatcher {
    fun blockedOrUnmatched(myUid: String, peerId: String, conversationId: String): Flow<Boolean>
}

/** Keeps the process and the microphone alive while a call is active (see `CallService`). */
interface CallForeground {
    fun onCallActive(video: Boolean, peerName: String)
    fun onCallInactive()
}

/**
 * Rings the user for an incoming call, independent of any screen: the app may be in the background. The manager calls
 * [ring] when a call enters `Incoming` and [stop] on every transition out of it. A push handler (P6.2) can use the
 * same implementation to alert before the manager is listening.
 */
interface CallAlerter {
    fun ring(session: CallSession)
    fun stop()
}

enum class CallDirection { OUTGOING, INCOMING }

data class CallSession(
    val callId: String,
    val conversationId: String,
    val peer: CallPeer,
    val type: String,
    val direction: CallDirection
) {
    val isVideo: Boolean get() = type == CallType.VIDEO
}

/** `Idle → Outgoing → Connecting → Connected → Ended` and `Idle → Incoming → Connecting → Connected → Ended`. */
sealed interface CallState {
    data object Idle : CallState
    data class Outgoing(val session: CallSession, val ringing: Boolean) : CallState
    data class Incoming(val session: CallSession) : CallState
    data class Connecting(val session: CallSession) : CallState
    data class Connected(val session: CallSession, val connectedAtMs: Long) : CallState
    data class Ended(val session: CallSession, val reason: CallEndReason, val durationSec: Int) : CallState
}

val CallState.session: CallSession?
    get() = when (this) {
        CallState.Idle -> null
        is CallState.Outgoing -> session
        is CallState.Incoming -> session
        is CallState.Connecting -> session
        is CallState.Connected -> session
        is CallState.Ended -> session
    }

/** What the in-call screen shows besides the state. */
data class CallControls(
    val muted: Boolean = false,
    val speakerOn: Boolean = false,
    /** True when this device has a camera in the call (not for voice calls or a video call answered by voice). */
    val hasLocalCamera: Boolean = false,
    val cameraOn: Boolean = false,
    val remoteCameraOn: Boolean = false,
    val weakNetwork: Boolean = false,
    /** Seconds left of the 10 s reconnect window, null while the connection is fine. */
    val reconnectSecondsLeft: Int? = null,
    val notice: String? = null
)

sealed interface StartCallResult {
    /** The outgoing screen should be shown (also for a second tap while a call is already shown). */
    data object Started : StartCallResult
    data class Failed(val message: String) : StartCallResult
}

const val RING_WINDOW_MS = 30_000L
const val CONNECT_WINDOW_MS = 30_000L
const val RECONNECT_WINDOW_SEC = 10
const val STATS_INTERVAL_MS = 2_000L
const val WEAK_LOSS_PERCENT = 10.0
const val WEAK_RTT_MS = 800.0
private const val FINISH_WAIT_MS = 3_000L
private const val SERVER_TIME_WAIT_MS = 5_000L

/**
 * Single owner of the call state (design decisions 3, 5, 6, 8, 9): timers, the rule for crossed calls, the busy
 * reply, the reconnect window and the single call-log row all live here. Everything runs on one logical thread.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class CallManager internal constructor(
    private val repository: CallRepository,
    private val engines: WebRtcEngineFactory,
    private val session: SessionRepository,
    private val peers: CallPeerDirectory,
    private val safety: CallSafetyWatcher,
    private val foreground: CallForeground,
    private val alerter: CallAlerter,
    scope: CoroutineScope,
    private val clock: () -> Long
) {
    @Inject
    constructor(
        repository: CallRepository,
        engines: WebRtcEngineFactory,
        session: SessionRepository,
        peers: CallPeerDirectory,
        safety: CallSafetyWatcher,
        foreground: CallForeground,
        alerter: CallAlerter,
        @ApplicationScope scope: CoroutineScope
    ) : this(repository, engines, session, peers, safety, foreground, alerter, scope, { System.currentTimeMillis() })

    private val dispatcher: CoroutineDispatcher =
        (scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher).limitedParallelism(1)
    private val cs = CoroutineScope(scope.coroutineContext + dispatcher)

    private val _state = MutableStateFlow<CallState>(CallState.Idle)
    val state: StateFlow<CallState> = _state

    private val _controls = MutableStateFlow(CallControls())
    val controls: StateFlow<CallControls> = _controls

    private val _answerRequested = MutableStateFlow(false)

    /** True after "Trả lời" on the incoming-call notification, until the call screen has handled it. */
    val answerRequested: StateFlow<Boolean> = _answerRequested

    fun requestAnswer() { if (_state.value is CallState.Incoming) _answerRequested.value = true }
    fun consumeAnswerRequest() { _answerRequested.value = false }

    /** Runs [block] in the manager's own scope: a caller that is cancelled (a closed screen) cannot abandon it half-way. */
    private suspend fun <T> inOwnScope(block: suspend () -> T): T = cs.async { block() }.await()

    private class Active(
        var call: Call,
        val me: String,
        val role: CallRole,
        val session: CallSession,
        val engine: WebRtcEngine,
        val job: Job
    ) {
        var answerApplied = false
        var connected = false
        var connectedAt = 0L
        var finishing = false
        var showEnded = true
        var reconnectJob: Job? = null
        var statsJob: Job? = null
        var connectJob: Job? = null
        var ringJob: Job? = null
    }

    private var active: Active? = null
    private var starting = false
    private var startingPeerId: String? = null
    private var cancelStart = false
    private var started = false
    private var incoming: Call? = null
    private var incomingJob: Job? = null
    private val handledIncoming = HashSet<String>()

    /** False while the app runs on fake data: calls need the server. */
    val callsAvailable: Boolean get() = repository.isAvailable

    /** The engine of the running call, for the video renderers; null when no call runs. */
    val activeEngine: WebRtcEngine? get() = active?.engine

    /** Starts listening for incoming calls of the signed-in user; safe to call more than once. */
    fun start() {
        if (started) return
        started = true
        // The alert follows the state itself, so every way out of Incoming (answered, declined, cancelled, timed out,
        // signed out) silences it and no screen has to ring.
        cs.launch {
            _state.map { (it as? CallState.Incoming)?.session }.distinctUntilChanged().collect { incoming ->
                if (incoming != null) {
                    alerter.ring(incoming)
                } else {
                    alerter.stop()
                    _answerRequested.value = false
                }
            }
        }
        cs.launch {
            session.state.map { (it as? SessionState.SignedIn)?.uid }.distinctUntilChanged().collectLatest { uid ->
                if (uid == null) abortAll() else listenIncoming(uid)
            }
        }
    }

    private suspend fun listenIncoming(uid: String) {
        repository.observeIncomingRinging(uid)
            .retryWhen { _, _ -> delay(RETRY_MS); true }
            .collect { calls -> calls.sortedWith(compareBy({ it.createdAt }, { it.id })).forEach { onIncoming(uid, it) } }
    }

    private suspend fun onIncoming(uid: String, call: Call) {
        if (call.id in handledIncoming) return
        handledIncoming += call.id
        if (clock() - call.createdAt > RING_WINDOW_MS) return
        // My own call to this person is being created: decide only once it exists (crossed calls, design decision 5).
        while (starting && startingPeerId == call.callerId) delay(20)
        val current = active
        when {
            current == null && !starting && incoming == null -> present(uid, call)
            current != null && current.role == CallRole.CALLER && current.call.calleeId == call.callerId &&
                current.call.status == CallStatus.RINGING -> resolveCrossed(uid, current, call)
            else -> repository.finish(call, CallStatus.BUSY, setOf(CallStatus.RINGING), uid, CallEndReason.Busy, 0, true)
        }
    }

    // ---- incoming ----

    private suspend fun present(uid: String, call: Call) {
        val peer = peers.peer(call.conversationId, uid) ?: CallPeer(call.callerId, "Người dùng", false)
        incoming = call
        _state.value = CallState.Incoming(CallSession(call.id, call.conversationId, peer, call.type, CallDirection.INCOMING))
        incomingJob?.cancel()
        incomingJob = cs.launch {
            val remaining = RING_WINDOW_MS - (clock() - call.createdAt)
            launch { delay(remaining.coerceAtLeast(0)); dropIncoming(call.id) }
            repository.observeCall(call.id).catch { }.collect { latest ->
                if (latest == null || latest.status != CallStatus.RINGING) dropIncoming(call.id)
            }
        }
    }

    private fun dropIncoming(callId: String) {
        if (incoming?.id != callId) return
        incoming = null
        incomingJob?.cancel()
        if ((_state.value as? CallState.Incoming)?.session?.callId == callId) _state.value = CallState.Idle
    }

    /** Answers the incoming call; [withVideo] false answers a video call by voice (camera stays off). */
    suspend fun accept(withVideo: Boolean, notice: String? = null) = inOwnScope {
        acceptNow(withVideo, notice)
    }

    private suspend fun acceptNow(withVideo: Boolean, notice: String?) {
        val call = incoming ?: return
        val uid = session.currentUserIdOrNull() ?: return
        val shown = (_state.value as? CallState.Incoming)?.session ?: return
        incoming = null
        incomingJob?.cancel()
        val video = call.type == CallType.VIDEO && withVideo
        val engine = try {
            engines.create().also { it.start(video, speaker = call.type == CallType.VIDEO) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            dropFailedIncoming(call, uid)
            return
        }
        val answer = try {
            engine.createAnswer(call.offerSdp)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            engine.close()
            dropFailedIncoming(call, uid)
            return
        }
        when (repository.accept(call.id, answer, video)) {
            is AppResult.Success -> begin(call, uid, CallRole.CALLEE, shown, engine, hasCamera = video, notice = notice)
            else -> {
                engine.close()
                _state.value = CallState.Idle
            }
        }
    }

    private suspend fun dropFailedIncoming(call: Call, uid: String) {
        _state.value = CallState.Idle
        repository.finish(call, CallStatus.ENDED, setOf(CallStatus.RINGING), uid, CallEndReason.Unreachable, 0, false)
    }

    suspend fun decline() = inOwnScope {
        val call = incoming ?: return@inOwnScope
        val uid = session.currentUserIdOrNull() ?: return@inOwnScope
        dropIncoming(call.id)
        repository.finish(call, CallStatus.DECLINED, setOf(CallStatus.RINGING), uid, CallEndReason.Declined, 0, true)
        Unit
    }

    // ---- outgoing ----

    /**
     * Places a call to [peerId] in [conversationId]. A second call while one is shown (double tap, or the peer is
     * already ringing here) does not create another call. [notice] is shown on the call screen, e.g. a camera fallback.
     */
    suspend fun startCall(conversationId: String, peerId: String, type: String, notice: String? = null): StartCallResult =
        inOwnScope { startCallNow(conversationId, peerId, type, notice) }

    private suspend fun startCallNow(conversationId: String, peerId: String, type: String, notice: String?): StartCallResult {
        if (!repository.isAvailable) return StartCallResult.Failed(CALLS_NEED_SERVER_MESSAGE)
        val uid = session.currentUserIdOrNull() ?: return StartCallResult.Failed("Bạn chưa đăng nhập")
        if (starting || active != null || incoming != null) return StartCallResult.Started
        starting = true
        startingPeerId = peerId
        cancelStart = false
        var engine: WebRtcEngine? = null
        var handedOver = false
        var shownDraft = false
        try {
            repository.findRingingCall(peerId, uid)?.takeIf { clock() - it.createdAt <= RING_WINDOW_MS }?.let {
                handledIncoming += it.id
                present(uid, it)
                return StartCallResult.Started
            }
            val peer = peers.peer(conversationId, uid) ?: return StartCallResult.Failed("Không tìm thấy cuộc trò chuyện")
            val video = type == CallType.VIDEO
            val draft = CallSession("", conversationId, peer, type, CallDirection.OUTGOING)
            _state.value = CallState.Outgoing(draft, ringing = false)
            shownDraft = true
            _controls.value = CallControls(speakerOn = video, hasLocalCamera = video, cameraOn = video, notice = notice)
            engine = engines.create().also { it.start(video, speaker = video) }
            val offer = engine.createOffer()
            when (val created = repository.createCall(uid, peerId, conversationId, type, offer, video)) {
                is AppResult.Success -> {
                    handedOver = true
                    begin(created.data, uid, CallRole.CALLER, draft.copy(callId = created.data.id), engine, video, notice)
                }
                else -> {
                    // Includes the server refusing a blocked pair: the caller only learns "Không liên lạc được".
                    engine.close()
                    handedOver = true
                    shownDraft = false
                    _state.value = CallState.Ended(draft, CallEndReason.Unreachable, 0)
                }
            }
            if (cancelStart && active != null) finishActive(CallEndReason.HungUp, showEnded = false)
            return StartCallResult.Started
        } catch (e: Exception) {
            // Cancellation (app shutdown) or a failing engine: nothing may stay half-started.
            if (e is CancellationException) throw e
            return StartCallResult.Failed("Không thể bắt đầu cuộc gọi")
        } finally {
            starting = false
            startingPeerId = null
            if (!handedOver) {
                engine?.close()
                if (shownDraft && (_state.value as? CallState.Outgoing)?.session?.callId == "") _state.value = CallState.Idle
            }
        }
    }

    // ---- running call ----

    private fun begin(call: Call, uid: String, role: CallRole, shown: CallSession, engine: WebRtcEngine, hasCamera: Boolean, notice: String?) {
        val video = call.type == CallType.VIDEO
        val job = Job(cs.coroutineContext[Job])
        val a = Active(call, uid, role, shown, engine, job)
        active = a
        _controls.value = CallControls(speakerOn = video, hasLocalCamera = hasCamera, cameraOn = hasCamera, notice = notice)
        foreground.onCallActive(hasCamera, shown.peer.name)
        val scope = CoroutineScope(cs.coroutineContext + job)
        if (role == CallRole.CALLER) {
            _state.value = CallState.Outgoing(shown, ringing = true)
            a.ringJob = scope.launch {
                delay(RING_WINDOW_MS)
                finishActive(CallEndReason.NoAnswer, showEnded = true)
            }
        } else {
            enterConnecting(a)
        }
        scope.launch { repository.observeCall(call.id).catch { }.collect { onCallUpdate(a, it) } }
        scope.launch {
            engine.localCandidates.collect { repository.addCandidate(call.id, role, it) }
        }
        val peerRole = if (role == CallRole.CALLER) CallRole.CALLEE else CallRole.CALLER
        scope.launch {
            repository.observeCandidates(call.id, peerRole).catch { }.collect { engine.addRemoteCandidate(it) }
        }
        scope.launch { engine.iceState.collect { onIce(a, it) } }
        scope.launch {
            safety.blockedOrUnmatched(uid, call.peerOf(uid), call.conversationId).catch { }.filter { it }
                .collect { finishActive(CallEndReason.Blocked, showEnded = true) }
        }
    }

    private fun enterConnecting(a: Active) {
        a.ringJob?.cancel()
        _state.value = CallState.Connecting(a.session)
        val scope = CoroutineScope(cs.coroutineContext + a.job)
        a.connectJob = scope.launch {
            delay(CONNECT_WINDOW_MS)
            finishActive(CallEndReason.Unreachable, showEnded = true)
        }
    }

    private suspend fun onCallUpdate(a: Active, latest: Call?) {
        if (active !== a) return
        if (latest == null) {
            endLocal(a, CallEndReason.Unreachable, 0, showEnded = true)
            return
        }
        a.call = latest
        _controls.value = _controls.value.copy(
            remoteCameraOn = if (a.role == CallRole.CALLER) latest.calleeCameraOn else latest.callerCameraOn
        )
        when {
            latest.status in CallStatus.terminal -> endFromDoc(a, latest)
            a.role == CallRole.CALLER && latest.status == CallStatus.ACCEPTED && !a.answerApplied &&
                latest.answerSdp.isNotEmpty() -> {
                a.answerApplied = true
                enterConnecting(a)
                try {
                    a.engine.setRemoteAnswer(latest.answerSdp)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    finishActive(CallEndReason.Unreachable, showEnded = true)
                }
            }
        }
    }

    private fun endFromDoc(a: Active, call: Call) {
        val reason = when (call.status) {
            CallStatus.DECLINED -> CallEndReason.Declined
            CallStatus.BUSY -> CallEndReason.Busy
            CallStatus.MISSED -> CallEndReason.NoAnswer
            CallStatus.CANCELLED -> CallEndReason.Cancelled
            else -> CallEndReason.fromStored(call.endReason)
        }
        endLocal(a, reason, call.durationSec, showEnded = a.showEnded)
    }

    private fun onIce(a: Active, ice: IceState) {
        if (active !== a) return
        val scope = CoroutineScope(cs.coroutineContext + a.job)
        when (ice) {
            IceState.CONNECTED -> {
                a.reconnectJob?.cancel()
                a.reconnectJob = null
                _controls.value = _controls.value.copy(reconnectSecondsLeft = null)
                if (!a.connected && _state.value is CallState.Connecting) {
                    a.connected = true
                    a.connectedAt = clock()
                    a.connectJob?.cancel()
                    _state.value = CallState.Connected(a.session, a.connectedAt)
                    a.statsJob = scope.launch { pollStats(a) }
                }
            }
            IceState.DISCONNECTED -> if (a.connected && a.reconnectJob == null) {
                a.reconnectJob = scope.launch {
                    for (left in RECONNECT_WINDOW_SEC downTo 1) {
                        _controls.value = _controls.value.copy(reconnectSecondsLeft = left)
                        delay(1_000)
                    }
                    finishActive(CallEndReason.Lost, showEnded = true)
                }
            }
            IceState.FAILED -> scope.launch {
                finishActive(if (a.connected) CallEndReason.Lost else CallEndReason.Unreachable, showEnded = true)
            }
            else -> Unit
        }
    }

    private suspend fun pollStats(a: Active) {
        while (active === a) {
            delay(STATS_INTERVAL_MS)
            val sample = a.engine.sampleStats()
            val weak = sample != null && (sample.packetLossPercent > WEAK_LOSS_PERCENT || sample.roundTripMs > WEAK_RTT_MS)
            if (_controls.value.weakNetwork != weak) _controls.value = _controls.value.copy(weakNetwork = weak)
        }
    }

    /** Hang-up: ends the running call for both users; while still ringing it cancels the call. */
    suspend fun hangUp() = inOwnScope {
        val a = active
        if (a == null) {
            // Hang-up while the call is still being created: cancel it as soon as it exists.
            if (starting) cancelStart = true
            return@inOwnScope
        }
        finishActive(CallEndReason.HungUp, showEnded = a.call.status != CallStatus.RINGING)
    }

    /** Moves the call to its terminal state with the single call-log row; the peer ends from the document. */
    private suspend fun finishActive(reason: CallEndReason, showEnded: Boolean) {
        val a = active ?: return
        if (a.finishing) return
        a.finishing = true
        a.showEnded = showEnded
        val duration = if (a.connected) ((clock() - a.connectedAt) / 1000).toInt().coerceAtLeast(0) else 0
        val attempts = if (a.call.status == CallStatus.RINGING) {
            listOf(Triple(CallStatus.MISSED, setOf(CallStatus.RINGING), 0), Triple(CallStatus.ENDED, setOf(CallStatus.ACCEPTED), duration))
        } else {
            listOf(Triple(CallStatus.ENDED, setOf(CallStatus.ACCEPTED), duration))
        }
        var settled = false
        for ((status, from, seconds) in attempts) {
            when (val result = repository.finish(a.call, status, from, a.me, reason, seconds, writeLog = true)) {
                is AppResult.Success -> if (result.data) { endLocal(a, reason, seconds, showEnded); return } else continue
                // shortcut: when the write fails (offline) the call ends here only; the peer ends on its own ICE failure.
                else -> { settled = true; endLocal(a, reason, duration, showEnded); return }
            }
        }
        if (!settled) {
            // The call had already ended: the document observer ends it with the winner's values; guard against a missed update.
            CoroutineScope(cs.coroutineContext).launch {
                delay(FINISH_WAIT_MS)
                if (active === a) endLocal(a, reason, duration, showEnded)
            }
        }
    }

    private fun endLocal(a: Active, reason: CallEndReason, durationSec: Int, showEnded: Boolean) {
        if (active !== a) return
        teardown(a)
        _state.value = if (showEnded) CallState.Ended(a.session, reason, durationSec) else CallState.Idle
    }

    private fun teardown(a: Active) {
        active = null
        a.job.cancel()
        a.engine.close()
        foreground.onCallInactive()
        _controls.value = CallControls()
    }

    /**
     * Sign-out: tell the peer first (best effort, the session may already be gone and the write refused), then drop
     * the local state whatever the outcome so nothing keeps ringing or capturing.
     */
    private suspend fun abortAll() {
        val a = active
        val ringing = incoming
        if (a != null && !a.finishing) {
            withTimeoutOrNull(FINISH_WAIT_MS) { finishActive(CallEndReason.HungUp, showEnded = false) }
        }
        if (ringing != null) {
            withTimeoutOrNull(FINISH_WAIT_MS) {
                repository.finish(ringing, CallStatus.DECLINED, setOf(CallStatus.RINGING), ringing.calleeId, CallEndReason.Declined, 0, true)
            }
        }
        active?.let { teardown(it) }
        incoming = null
        incomingJob?.cancel()
        _state.value = CallState.Idle
    }

    /** Leaves the ended screen. */
    fun dismiss() {
        if (_state.value is CallState.Ended) _state.value = CallState.Idle
    }

    // ---- crossed calls (design decision 5) ----

    private suspend fun resolveCrossed(uid: String, mine: Active, other: Call) {
        // Both clients compare the server times; the later call is cancelled by its own caller. My own call only has
        // a device-time estimate until the server stamps it, so wait for that snapshot (the clocks may differ).
        val mineOnServer = if (mine.call.pendingWrite) {
            withTimeoutOrNull(SERVER_TIME_WAIT_MS) {
                repository.observeCall(mine.call.id).filter { it != null && !it.pendingWrite }.catch { }.first()
            }
        } else {
            mine.call
        }
        val current = active ?: return
        // shortcut: when the server never confirmed my create in time (offline) both sides fall back to the smaller call id,
        // which differs from the server-time rule only when the clocks disagree; upgrade with a server-side arbiter.
        val otherWins = if (mineOnServer != null) isEarlier(other, mineOnServer) else other.id < current.call.id
        if (current !== mine || !otherWins) return
        current.finishing = true
        repository.finish(current.call, CallStatus.CANCELLED, setOf(CallStatus.RINGING), uid, CallEndReason.Cancelled, 0, writeLog = false)
        teardown(current)
        _state.value = CallState.Idle
        present(uid, other)
    }

    // ---- controls ----

    // Toggles are read-modify-write on the controls: they all run on the manager's dispatcher so two quick taps never lose one.

    fun toggleMute() {
        cs.launch {
            val a = active ?: return@launch
            val muted = !_controls.value.muted
            a.engine.setMicMuted(muted)
            _controls.value = _controls.value.copy(muted = muted)
        }
    }

    fun toggleSpeaker() {
        cs.launch {
            val a = active ?: return@launch
            val on = !_controls.value.speakerOn
            a.engine.setSpeaker(on)
            _controls.value = _controls.value.copy(speakerOn = on)
        }
    }

    fun toggleCamera() {
        cs.launch {
            val a = active ?: return@launch
            if (!_controls.value.hasLocalCamera) return@launch
            val on = !_controls.value.cameraOn
            a.engine.setCameraEnabled(on)
            _controls.value = _controls.value.copy(cameraOn = on)
            // The service type follows the media in use: the camera type is only held while the camera is on.
            foreground.onCallActive(on, a.session.peer.name)
            repository.setCameraOn(a.call.id, a.role, on)
        }
    }

    fun flipCamera() {
        cs.launch {
            val a = active ?: return@launch
            if (_controls.value.hasLocalCamera) a.engine.flipCamera()
        }
    }
}

private const val RETRY_MS = 3_000L
