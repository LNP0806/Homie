package com.homie.app.feature.matching.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieGlassOverlaySheet
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.call.CallControls
import com.homie.app.feature.matching.call.CallEndReason
import com.homie.app.feature.matching.call.CallSession
import com.homie.app.feature.matching.call.CallState
import com.homie.app.feature.matching.call.CallType
import com.homie.app.feature.matching.call.WebRtcEngine
import com.homie.app.feature.matching.call.formatDuration
import com.homie.app.feature.matching.call.session
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val CallOnBackground = Color.White
private val CallMuted = Color(0xCCDAEBF5)
private val CallDanger = Color(0xFFE5484D)
private val CallAccept = Color(0xFF10B981)
private val CallActiveIconTint = Color(0xFF07141E)

/** Text under the name for every state of the call; also read by the tests of the wording. */
fun callStatusText(state: CallState, controls: CallControls, elapsedSec: Int): String = when (state) {
    CallState.Idle -> ""
    is CallState.Outgoing -> if (state.ringing) "Đang đổ chuông…" else "Đang gọi…"
    is CallState.Incoming -> if (state.session.isVideo) "${state.session.peer.name} đang gọi video…" else "${state.session.peer.name} đang gọi…"
    is CallState.Connecting -> "Đang kết nối…"
    is CallState.Connected -> formatDuration(elapsedSec)
    is CallState.Ended -> endedText(state.reason, state.durationSec)
}.let { text ->
    val left = controls.reconnectSecondsLeft
    if (state is CallState.Connected && left != null) "Đang kết nối lại… ($left s)" else text
}

fun endedText(reason: CallEndReason, durationSec: Int): String = when (reason) {
    CallEndReason.Declined -> "Đã từ chối"
    CallEndReason.NoAnswer -> "Không trả lời"
    CallEndReason.Busy -> "Máy bận"
    CallEndReason.Unreachable -> "Không liên lạc được"
    CallEndReason.Lost -> "Mất kết nối"
    CallEndReason.Cancelled -> "Cuộc gọi đã hủy"
    CallEndReason.HungUp, CallEndReason.Blocked ->
        if (durationSec > 0) "Cuộc gọi đã kết thúc · ${formatDuration(durationSec)}" else "Cuộc gọi đã kết thúc"
}

/** Route `matching/call`: renders the running or just-ended call; leaves when there is none. */
@Composable
fun CallScreen(onClose: () -> Unit, onOpenChat: (conversationId: String) -> Unit) {
    val viewModel: CallViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val controls by viewModel.controls.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val tokens = HomieTheme.tokens

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.onMessageShown() }
    }
    LaunchedEffect(state is CallState.Idle) { if (state is CallState.Idle) onClose() }

    val startCall = rememberRedialGate(viewModel)
    Box(
        Modifier
            .fillMaxSize()
            .background(tokens.deckBackdropGradient)
    ) {
        when (val current = state) {
            CallState.Idle -> Unit
            // The incoming screen is drawn once, by CallHost over every route; nothing is drawn here for it.
            is CallState.Incoming -> Unit
            else -> CallContent(
                state = current,
                controls = controls,
                engine = { viewModel.engine },
                onHangUp = viewModel::hangUp,
                onMute = viewModel::toggleMute,
                onSpeaker = viewModel::toggleSpeaker,
                onCamera = viewModel::toggleCamera,
                onFlip = viewModel::flipCamera,
                onReport = viewModel::report,
                onBlock = viewModel::block,
                onRedial = startCall,
                onMessage = { session -> viewModel.dismiss(); onOpenChat(session.conversationId) },
                onDismiss = viewModel::dismiss
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

/** "Gọi lại": same permission flow as the first call, then a new call to the same person. */
@Composable
private fun rememberRedialGate(viewModel: CallViewModel): (CallSession) -> Unit {
    var pending by remember { mutableStateOf<CallSession?>(null) }
    val gate = rememberCallPermissionGate { result ->
        pending?.let { s ->
            viewModel.startCall(
                s.conversationId,
                s.peer.uid,
                if (s.isVideo && result.useCamera) CallType.VIDEO else CallType.VOICE,
                result.notice
            )
        }
    }
    return { session -> if (viewModel.ensureCallsAvailable()) { pending = session; gate(session.isVideo) } }
}

@Composable
private fun CallContent(
    state: CallState,
    controls: CallControls,
    engine: () -> WebRtcEngine?,
    onHangUp: () -> Unit,
    onMute: () -> Unit,
    onSpeaker: () -> Unit,
    onCamera: () -> Unit,
    onFlip: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onRedial: (CallSession) -> Unit,
    onMessage: (CallSession) -> Unit,
    onDismiss: () -> Unit
) {
    val session = state.session ?: return
    val ended = state is CallState.Ended
    val elapsed = rememberElapsedSec(state)
    val activeEngine = engine()
    val connected = state is CallState.Connected
    val showRemoteVideo = connected && session.isVideo && controls.remoteCameraOn && activeEngine != null
    var confirmBlock by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        if (showRemoteVideo) {
            WebRtcVideoView(activeEngine!!, local = false, modifier = Modifier.fillMaxSize().testTag("remote-video"))
            // Keeps the white text readable over a bright picture.
            Box(Modifier.fillMaxSize().background(Color(0x6607141E)))
        }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                ) {
                    Text(
                        text = if (session.isVideo) "Gọi video" else "Gọi thoại",
                        color = CallOnBackground,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
                if (!ended) CallMenu(session.peer.name, onReport = onReport, onBlock = { confirmBlock = true })
            }
            if (!showRemoteVideo) {
                Spacer(Modifier.height(48.dp))
                HomieAvatar(
                    name = session.peer.name,
                    size = 120.dp,
                    showGradientRing = true,
                    isVerified = session.peer.verified
                )
                Spacer(Modifier.height(18.dp))
            } else {
                Spacer(Modifier.height(16.dp))
            }
            Text(
                text = session.peer.name,
                color = CallOnBackground,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            VerifiedLabel(session.peer.verified)
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Text(
                    text = callStatusText(state, controls, elapsed),
                    color = CallOnBackground,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            Banners(controls)
            Spacer(Modifier.weight(1f))
            if (ended) {
                EndedActions(session, onRedial, onMessage, onDismiss)
            } else {
                Text(
                    text = "Homie không ghi âm/ghi hình cuộc gọi",
                    color = CallMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
                InCallControls(session, controls, onMute, onSpeaker, onCamera, onFlip, onHangUp)
            }
        }
        if (!ended && activeEngine != null && controls.hasLocalCamera && controls.cameraOn && state !is CallState.Connecting) {
            LocalPreview(activeEngine, containerWidthPx, containerHeightPx)
        }
    }
    if (confirmBlock) {
        HomieConfirmDialog(
            title = "Chặn ${session.peer.name}?",
            message = "Cuộc gọi sẽ kết thúc và hai bạn không liên lạc được với nhau.",
            confirmLabel = "Chặn",
            dismissLabel = "Hủy",
            isDestructive = true,
            onConfirm = {
                confirmBlock = false
                onBlock()
            },
            onDismiss = { confirmBlock = false }
        )
    }
}

/** Seconds since the call connected, ticking once a second; 0 in any other state. */
@Composable
private fun rememberElapsedSec(state: CallState): Int {
    var elapsed by remember(state) { mutableStateOf(0) }
    if (state is CallState.Connected) {
        LaunchedEffect(state.connectedAtMs) {
            while (true) {
                elapsed = ((System.currentTimeMillis() - state.connectedAtMs) / 1000).toInt().coerceAtLeast(0)
                delay(500)
            }
        }
    }
    return elapsed
}

@Composable
private fun VerifiedLabel(verified: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (verified) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = if (verified) "Đã xác minh KYC" else "Chưa xác minh",
            color = CallMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun Banners(controls: CallControls) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (controls.weakNetwork) Banner("Mạng yếu…")
        controls.notice?.let { Banner(it) }
    }
}

@Composable
private fun Banner(text: String) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
        modifier = Modifier.padding(top = 8.dp)
    ) {
        Text(
            text = text,
            color = CallOnBackground,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CallMenu(peerName: String, onReport: () -> Unit, onBlock: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        HomieIconGlassButton(
            onClick = { open = true },
            contentDescription = "Thêm",
            darkOverlay = true
        ) {
            Icon(Icons.Rounded.MoreVert, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Báo cáo (kết thúc cuộc gọi)") }, onClick = { open = false; onReport() })
            DropdownMenuItem(text = { Text("Chặn $peerName") }, onClick = { open = false; onBlock() })
        }
    }
}

@Composable
private fun InCallControls(
    session: CallSession,
    controls: CallControls,
    onMute: () -> Unit,
    onSpeaker: () -> Unit,
    onCamera: () -> Unit,
    onFlip: () -> Unit,
    onHangUp: () -> Unit
) {
    HomieGlassOverlaySheet(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundControl(
                icon = if (controls.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                label = if (controls.muted) "Bật mic" else "Tắt mic",
                active = controls.muted,
                onClick = onMute
            )
            RoundControl(
                icon = if (controls.speakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                label = if (controls.speakerOn) "Tắt loa" else "Loa ngoài",
                active = controls.speakerOn,
                onClick = onSpeaker
            )
            if (session.type == CallType.VIDEO && controls.hasLocalCamera) {
                RoundControl(
                    icon = if (controls.cameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    label = if (controls.cameraOn) "Tắt cam" else "Bật cam",
                    active = !controls.cameraOn,
                    onClick = onCamera
                )
                RoundControl(
                    icon = Icons.Rounded.FlipCameraAndroid,
                    label = "Đổi cam",
                    active = false,
                    onClick = onFlip
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            FilledIconButton(
                onClick = onHangUp,
                modifier = Modifier
                    .size(64.dp)
                    .shadow(8.dp, CircleShape, ambientColor = CallDanger, spotColor = CallDanger)
                    .testTag("hang-up"),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = CallDanger,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.CallEnd, "Kết thúc cuộc gọi", modifier = Modifier.size(30.dp))
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun RoundControl(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        FilledIconButton(
            onClick = onClick,
            modifier = Modifier
                .size(52.dp)
                .border(1.dp, Color.White.copy(alpha = if (active) 0.7f else 0.24f), CircleShape),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (active) Color.White else Color.White.copy(alpha = 0.16f),
                contentColor = if (active) CallActiveIconTint else Color.White
            )
        ) {
            Icon(icon, label, modifier = Modifier.size(24.dp))
        }
        Text(label, color = CallMuted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun EndedActions(
    session: CallSession,
    onRedial: (CallSession) -> Unit,
    onMessage: (CallSession) -> Unit,
    onDismiss: () -> Unit
) {
    HomieGlassOverlaySheet(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomieGradientButton(
                text = "Gọi lại",
                onClick = { onRedial(session) },
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = { onMessage(session) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Nhắn tin", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = CallMuted, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** The own camera in a floating 20dp glass-bordered corner PiP window that can be dragged around. */
@Composable
private fun BoxScope.LocalPreview(
    engine: WebRtcEngine,
    containerWidthPx: Float,
    containerHeightPx: Float
) {
    val tokens = HomieTheme.tokens
    val density = LocalDensity.current
    val previewW = with(density) { 104.dp.toPx() }
    val previewH = with(density) { 152.dp.toPx() }
    val marginPx = with(density) { 16.dp.toPx() }
    val topBasePx = with(density) { 64.dp.toPx() }
    val minX = -(containerWidthPx - previewW - marginPx * 2f).coerceAtLeast(0f)
    val maxX = 0f
    val minY = -topBasePx.coerceAtMost(containerHeightPx * 0.2f)
    val maxY = (containerHeightPx - previewH - topBasePx - marginPx * 2f).coerceAtLeast(0f)
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }
    val pipShape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .statusBarsPadding()
            .padding(top = 64.dp, end = 16.dp)
            .align(Alignment.TopEnd)
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .size(width = 104.dp, height = 152.dp)
            .shadow(10.dp, pipShape)
            .clip(pipShape)
            .background(Color.Black)
            .border(1.5.dp, tokens.overlayBorder, pipShape)
            .pointerInput(minX, maxX, minY, maxY) {
                detectDragGestures { change, drag ->
                    change.consume()
                    offsetX = (offsetX + drag.x).coerceIn(minX, maxX)
                    offsetY = (offsetY + drag.y).coerceIn(minY, maxY)
                }
            }
            .testTag("local-preview")
    ) {
        WebRtcVideoView(engine, local = true, modifier = Modifier.fillMaxSize())
    }
}

/** Ringing screen shared by the full-screen overlay and the call route. */
@Composable
fun IncomingCallContent(
    session: CallSession,
    onDecline: () -> Unit,
    onAnswerVoice: () -> Unit,
    onAnswerVideo: () -> Unit
) {
    val tokens = HomieTheme.tokens
    Column(
        // Swallows touches so nothing under the incoming screen can be tapped.
        Modifier
            .fillMaxSize()
            .background(tokens.deckBackdropGradient)
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(64.dp))
        HomieAvatar(
            name = session.peer.name,
            size = 124.dp,
            showGradientRing = true,
            isVerified = session.peer.verified
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = session.peer.name,
            color = CallOnBackground,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        VerifiedLabel(session.peer.verified)
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (session.isVideo) "${session.peer.name} đang gọi video…" else "${session.peer.name} đang gọi…",
            color = CallOnBackground,
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "Số điện thoại không hiển thị",
            color = CallMuted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 6.dp)
        )
        Spacer(Modifier.weight(1f))
        HomieGlassOverlaySheet(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 18.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                AnswerButton(Icons.Rounded.CallEnd, "Từ chối", CallDanger, onDecline, "decline")
                if (session.isVideo) {
                    AnswerButton(Icons.Rounded.Call, "Trả lời giọng", CallAccept, onAnswerVoice, "answer-voice")
                    AnswerButton(Icons.Rounded.Videocam, "Trả lời video", CallAccept, onAnswerVideo, "answer-video")
                } else {
                    AnswerButton(Icons.Rounded.Call, "Trả lời", CallAccept, onAnswerVoice, "answer-voice")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun AnswerButton(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    tag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 4.dp)) {
        FilledIconButton(
            onClick = onClick,
            modifier = Modifier
                .size(64.dp)
                .shadow(8.dp, CircleShape, ambientColor = color, spotColor = color)
                .testTag(tag),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = color, contentColor = Color.White)
        ) {
            Icon(icon, label, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = CallOnBackground, style = MaterialTheme.typography.labelMedium)
    }
}
