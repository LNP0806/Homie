package com.homie.app.feature.matching.call

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.webrtc.EglBase
import org.webrtc.SurfaceViewRenderer

enum class IceState { NEW, CHECKING, CONNECTED, DISCONNECTED, FAILED, CLOSED }

/** One sample of the connection quality; [CallManager] flags a weak network from it. */
data class NetworkSample(val packetLossPercent: Double, val roundTripMs: Double)

/**
 * The media side of one call: a peer connection with local audio (and video), created per call by
 * [WebRtcEngineFactory]. All call rules live in [CallManager], which only talks to this interface.
 */
interface WebRtcEngine {
    val iceState: StateFlow<IceState>

    /** Local ICE candidates, to be written to the signalling store; buffered until collected. */
    val localCandidates: Flow<IceCandidateData>

    /** Shared EGL context of the video renderers. */
    val eglBaseContext: EglBase.Context

    /** Opens the microphone (and the front camera when [video]) and routes audio to the speaker or earpiece. */
    fun start(video: Boolean, speaker: Boolean)

    suspend fun createOffer(): String

    /** Sets the caller's [offerSdp] and returns the answer. */
    suspend fun createAnswer(offerSdp: String): String

    suspend fun setRemoteAnswer(sdp: String)

    /** Candidates that arrive before the remote description are held back and applied once it is set. */
    suspend fun addRemoteCandidate(candidate: IceCandidateData)

    fun setMicMuted(muted: Boolean)
    fun setCameraEnabled(enabled: Boolean)
    fun flipCamera()
    fun setSpeaker(on: Boolean)

    /** Packet loss and round trip of the running call, null when not measurable yet. */
    suspend fun sampleStats(): NetworkSample?

    fun attachRenderer(local: Boolean, view: SurfaceViewRenderer)
    fun detachRenderer(local: Boolean, view: SurfaceViewRenderer)

    fun close()
}

fun interface WebRtcEngineFactory {
    fun create(): WebRtcEngine
}
