package com.homie.app.feature.matching.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.call.CallSession
import com.homie.app.feature.matching.call.CallState
import com.homie.app.feature.matching.call.formatDuration
import kotlinx.coroutines.delay

private fun CallState.isRunning() =
    this is CallState.Outgoing || this is CallState.Connecting || this is CallState.Connected

/**
 * App-wide part of the call UI, composed once above all routes in `HomieApp`: starts the incoming-call listener,
 * opens the call screen when a call starts or ends, and draws the incoming-call screen over any route.
 */
@Composable
fun CallHost(currentRoute: String?, callRoute: String, openCall: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: CallViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val previous = remember { mutableStateOf<CallState>(CallState.Idle) }

    // A call that starts (outgoing or answered) or that just ended is shown on the call screen.
    LaunchedEffect(state::class) {
        val before = previous.value
        previous.value = state
        val becameRunning = state.isRunning() && !before.isRunning()
        val justEnded = state is CallState.Ended && before !is CallState.Ended
        if ((becameRunning || justEnded) && currentRoute != callRoute) openCall()
    }

    val incoming = state as? CallState.Incoming
    if (incoming != null) {
        val answerRequested by viewModel.answerRequested.collectAsStateWithLifecycle()
        IncomingCallScreen(viewModel, incoming.session, autoAnswer = answerRequested)
    }
}

/**
 * Ringing screen with the permission flow of "Trả lời". It makes no sound: ringing belongs to `CallManager`, so it also
 * rings in the background. [autoAnswer] is "Trả lời" on the notification.
 */
@Composable
fun IncomingCallScreen(
    viewModel: CallViewModel,
    session: CallSession,
    autoAnswer: Boolean = false
) {
    BackHandler(enabled = true) { /* Prevent Back from popping underlying routes while ringing. */ }
    var wantVideo by remember { mutableStateOf(false) }
    val gate = rememberCallPermissionGate { result -> viewModel.accept(wantVideo && result.useCamera, result.notice) }
    LaunchedEffect(autoAnswer) {
        if (autoAnswer) {
            viewModel.consumeAnswerRequest()
            wantVideo = session.isVideo
            gate(session.isVideo)
        }
    }
    IncomingCallContent(
        session = session,
        onDecline = { viewModel.decline() },
        onAnswerVoice = { wantVideo = false; gate(false) },
        onAnswerVideo = { wantVideo = true; gate(true) }
    )
}

/** Sleek Ocean Teal floating glass pill: "Đang trong cuộc gọi · 02:10 – Quay lại". */
@Composable
fun InCallBar(
    onReturn: () -> Unit,
    modifier: Modifier = Modifier,
    applyNavBarPadding: Boolean = true
) {
    val viewModel: CallViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.isRunning()) return
    var elapsed by remember { mutableStateOf(0) }
    val connectedAt = (state as? CallState.Connected)?.connectedAtMs
    LaunchedEffect(connectedAt) {
        while (connectedAt != null) {
            elapsed = ((System.currentTimeMillis() - connectedAt) / 1000).toInt().coerceAtLeast(0)
            delay(500)
        }
    }
    val text = when {
        connectedAt != null -> "Đang trong cuộc gọi · ${formatDuration(elapsed)} – Quay lại"
        else -> "Đang trong cuộc gọi · Quay lại"
    }
    val tokens = HomieTheme.tokens

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyNavBarPadding) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    ambientColor = tokens.accentEnd,
                    spotColor = tokens.accentEnd
                )
                .clip(CircleShape)
                .background(tokens.accentGradient)
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .clickable(role = Role.Button, onClick = onReturn)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
