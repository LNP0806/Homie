package com.homie.app.feature.matching.call

import android.content.Context
import android.media.AudioManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val STUN_URL = "stun:stun.l.google.com:19302"
private const val CAPTURE_WIDTH = 640
private const val CAPTURE_HEIGHT = 480
private const val CAPTURE_FPS = 24

/** [WebRtcEngine] on the prebuilt Stream WebRTC (`org.webrtc`); STUN only, no TURN yet. */
class StreamWebRtcEngine(private val context: Context) : WebRtcEngine {

    private companion object {
        private var initialized = false

        @Synchronized
        fun initGlobals(context: Context) {
            if (initialized) return
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context.applicationContext).createInitializationOptions()
            )
            initialized = true
        }
    }

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val previousAudioMode = audioManager.mode
    private val previousSpeaker = audioManager.isSpeakerphoneOn

    private val eglBase: EglBase = EglBase.create()
    override val eglBaseContext: EglBase.Context get() = eglBase.eglBaseContext

    private val iceStateFlow = MutableStateFlow(IceState.NEW)
    override val iceState: StateFlow<IceState> = iceStateFlow

    private val candidates = Channel<IceCandidateData>(Channel.UNLIMITED)
    override val localCandidates: Flow<IceCandidateData> = candidates.receiveAsFlow()

    private val factory: PeerConnectionFactory
    private val peerConnection: PeerConnection
    private var audioTrack: AudioTrack? = null
    private var audioSource: AudioSource? = null
    private var videoSource: VideoSource? = null
    private var videoTrack: VideoTrack? = null
    private var capturer: VideoCapturer? = null
    private var textureHelper: SurfaceTextureHelper? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var remoteDescriptionSet = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidateData>()
    private val localSinks = mutableListOf<SurfaceViewRenderer>()
    private val remoteSinks = mutableListOf<SurfaceViewRenderer>()
    private var closed = false

    init {
        initGlobals(appContext)
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
            .setAudioDeviceModule(JavaAudioDeviceModule.builder(appContext).createAudioDeviceModule())
            .createPeerConnectionFactory()
        val config = PeerConnection.RTCConfiguration(
            listOf(PeerConnection.IceServer.builder(STUN_URL).createIceServer())
        ).apply { sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN }
        peerConnection = checkNotNull(factory.createPeerConnection(config, observer())) { "createPeerConnection failed" }
    }

    private fun observer() = object : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) {
            candidates.trySend(IceCandidateData(candidate.sdpMid, candidate.sdpMLineIndex, candidate.sdp))
        }

        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
            iceStateFlow.value = when (state) {
                PeerConnection.IceConnectionState.NEW -> IceState.NEW
                PeerConnection.IceConnectionState.CHECKING -> IceState.CHECKING
                PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> IceState.CONNECTED
                PeerConnection.IceConnectionState.DISCONNECTED -> IceState.DISCONNECTED
                PeerConnection.IceConnectionState.FAILED -> IceState.FAILED
                PeerConnection.IceConnectionState.CLOSED -> IceState.CLOSED
            }
        }

        override fun onTrack(transceiver: RtpTransceiver) {
            (transceiver.receiver.track() as? VideoTrack)?.let(::onRemoteVideo)
        }

        override fun onAddTrack(receiver: RtpReceiver, streams: Array<out org.webrtc.MediaStream>) {
            (receiver.track() as? VideoTrack)?.let(::onRemoteVideo)
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
        override fun onAddStream(stream: org.webrtc.MediaStream) = Unit
        override fun onRemoveStream(stream: org.webrtc.MediaStream) = Unit
        override fun onDataChannel(channel: org.webrtc.DataChannel) = Unit
        override fun onRenegotiationNeeded() = Unit
    }

    @Synchronized
    private fun onRemoteVideo(track: VideoTrack) {
        remoteVideoTrack = track
        remoteSinks.forEach { track.addSink(it) }
    }

    override fun start(video: Boolean, speaker: Boolean) {
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        setSpeaker(speaker)
        val micSource = factory.createAudioSource(MediaConstraints()).also { audioSource = it }
        audioTrack = factory.createAudioTrack("audio0", micSource).also {
            peerConnection.addTrack(it, listOf("stream0"))
        }
        if (video) startCamera()
    }

    private fun startCamera() {
        val enumerator = Camera2Enumerator(appContext)
        val name = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) } ?: enumerator.deviceNames.firstOrNull()
            ?: return
        val cameraCapturer = enumerator.createCapturer(name, null) ?: return
        val source = factory.createVideoSource(false).also { videoSource = it }
        val helper = SurfaceTextureHelper.create("homie-capture", eglBase.eglBaseContext)
        cameraCapturer.initialize(helper, appContext, source.capturerObserver)
        cameraCapturer.startCapture(CAPTURE_WIDTH, CAPTURE_HEIGHT, CAPTURE_FPS)
        capturer = cameraCapturer
        textureHelper = helper
        videoTrack = factory.createVideoTrack("video0", source).also {
            peerConnection.addTrack(it, listOf("stream0"))
            synchronized(this) { localSinks.forEach { sink -> it.addSink(sink) } }
        }
    }

    private fun constraints(video: Boolean) = MediaConstraints().apply {
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", video.toString()))
    }

    override suspend fun createOffer(): String {
        val offer = suspendCancellableCoroutine { cont ->
            peerConnection.createOffer(sdpObserver(onCreated = { cont.resume(it) }, onFailed = { cont.resumeWithException(IllegalStateException(it)) }), constraints(videoTrack != null))
        }
        setLocal(offer)
        return offer.description
    }

    override suspend fun createAnswer(offerSdp: String): String {
        setRemote(SessionDescription(SessionDescription.Type.OFFER, offerSdp))
        val answer = suspendCancellableCoroutine { cont ->
            peerConnection.createAnswer(sdpObserver(onCreated = { cont.resume(it) }, onFailed = { cont.resumeWithException(IllegalStateException(it)) }), MediaConstraints())
        }
        setLocal(answer)
        return answer.description
    }

    override suspend fun setRemoteAnswer(sdp: String) = setRemote(SessionDescription(SessionDescription.Type.ANSWER, sdp))

    private suspend fun setLocal(description: SessionDescription) = suspendCancellableCoroutine<Unit> { cont ->
        peerConnection.setLocalDescription(sdpObserver(onSet = { cont.resume(Unit) }, onFailed = { cont.resumeWithException(IllegalStateException(it)) }), description)
    }

    private suspend fun setRemote(description: SessionDescription) {
        suspendCancellableCoroutine<Unit> { cont ->
            peerConnection.setRemoteDescription(sdpObserver(onSet = { cont.resume(Unit) }, onFailed = { cont.resumeWithException(IllegalStateException(it)) }), description)
        }
        val queued = synchronized(this) {
            remoteDescriptionSet = true
            pendingRemoteCandidates.toList().also { pendingRemoteCandidates.clear() }
        }
        queued.forEach { peerConnection.addIceCandidate(IceCandidate(it.sdpMid, it.sdpMLineIndex, it.sdp)) }
    }

    override suspend fun addRemoteCandidate(candidate: IceCandidateData) {
        val ready = synchronized(this) {
            if (!remoteDescriptionSet) pendingRemoteCandidates += candidate
            remoteDescriptionSet
        }
        if (ready && !closed) peerConnection.addIceCandidate(IceCandidate(candidate.sdpMid, candidate.sdpMLineIndex, candidate.sdp))
    }

    override fun setMicMuted(muted: Boolean) {
        audioTrack?.setEnabled(!muted)
    }

    override fun setCameraEnabled(enabled: Boolean) {
        val track = videoTrack ?: return
        track.setEnabled(enabled)
        // Stopping the capture also turns the camera light off.
        runCatching {
            if (enabled) capturer?.startCapture(CAPTURE_WIDTH, CAPTURE_HEIGHT, CAPTURE_FPS) else capturer?.stopCapture()
        }
    }

    override fun flipCamera() {
        (capturer as? CameraVideoCapturer)?.switchCamera(null)
    }

    // shortcut: setSpeakerphoneOn is deprecated since API 31 but works on every supported API; move to setCommunicationDevice when minSdk reaches 31.
    @Suppress("DEPRECATION")
    override fun setSpeaker(on: Boolean) {
        audioManager.isSpeakerphoneOn = on
    }

    override suspend fun sampleStats(): NetworkSample? = suspendCancellableCoroutine { cont ->
        peerConnection.getStats { report ->
            var lost = 0.0
            var received = 0.0
            var rtt: Double? = null
            report.statsMap.values.forEach { stat ->
                when (stat.type) {
                    "inbound-rtp" -> {
                        lost += (stat.members["packetsLost"] as? Number)?.toDouble() ?: 0.0
                        received += (stat.members["packetsReceived"] as? Number)?.toDouble() ?: 0.0
                    }
                    "candidate-pair" -> if (stat.members["state"] == "succeeded" && stat.members["nominated"] == true) {
                        rtt = (stat.members["currentRoundTripTime"] as? Number)?.toDouble()?.times(1000)
                    }
                }
            }
            val total = lost + received
            val sample = rtt?.let { NetworkSample(if (total > 0) lost * 100 / total else 0.0, it) }
            if (cont.isActive) cont.resume(sample)
        }
    }

    @Synchronized
    override fun attachRenderer(local: Boolean, view: SurfaceViewRenderer) {
        if (closed) return
        view.init(eglBase.eglBaseContext, null)
        view.setEnableHardwareScaler(true)
        if (local) {
            localSinks += view
            videoTrack?.addSink(view)
        } else {
            remoteSinks += view
            remoteVideoTrack?.addSink(view)
        }
    }

    @Synchronized
    override fun detachRenderer(local: Boolean, view: SurfaceViewRenderer) {
        if (closed) return
        if (local) {
            localSinks -= view
            videoTrack?.removeSink(view)
        } else {
            remoteSinks -= view
            remoteVideoTrack?.removeSink(view)
        }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        // Sinks first: the native tracks are disposed below and a late removeSink would touch freed memory.
        videoTrack?.let { track -> localSinks.forEach { track.removeSink(it) } }
        remoteVideoTrack?.let { track -> remoteSinks.forEach { track.removeSink(it) } }
        localSinks.clear()
        remoteSinks.clear()
        candidates.close()
        runCatching { capturer?.stopCapture() }
        capturer?.dispose()
        textureHelper?.dispose()
        peerConnection.close()
        peerConnection.dispose()
        // Tracks and sources are owned by this engine; the native factory cannot be disposed before them.
        audioTrack?.dispose()
        videoTrack?.dispose()
        audioSource?.dispose()
        videoSource?.dispose()
        factory.dispose()
        eglBase.release()
        audioManager.isSpeakerphoneOn = previousSpeaker
        audioManager.mode = previousAudioMode
        iceStateFlow.value = IceState.CLOSED
    }

    private fun sdpObserver(
        onCreated: (SessionDescription) -> Unit = {},
        onSet: () -> Unit = {},
        onFailed: (String) -> Unit
    ) = object : SdpObserver {
        override fun onCreateSuccess(description: SessionDescription) = onCreated(description)
        override fun onSetSuccess() = onSet()
        override fun onCreateFailure(error: String) = onFailed(error)
        override fun onSetFailure(error: String) = onFailed(error)
    }
}

class StreamWebRtcEngineFactory(private val context: Context) : WebRtcEngineFactory {
    override fun create(): WebRtcEngine = StreamWebRtcEngine(context)
}
