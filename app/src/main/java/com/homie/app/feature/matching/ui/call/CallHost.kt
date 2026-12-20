package com.homie.app.feature.matching.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.feature.matching.call.CallState
import com.homie.app.feature.matching.call.CallType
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
    session: com.homie.app.feature.matching.call.CallSession,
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

/** "Đang trong cuộc gọi · 02:10 – Quay lại" shown on app screens while a call runs outside the call screen. */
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
    val rowModifier = if (applyNavBarPadding) {
        Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)
    } else {
        Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    }
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, modifier = modifier.fillMaxWidth().clickable(onClick = onReturn)) {
        Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Call, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Text(text, modifier = Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.onTertiaryContainer, style = MaterialTheme.typography.labelLarge)
        }
    }
}
