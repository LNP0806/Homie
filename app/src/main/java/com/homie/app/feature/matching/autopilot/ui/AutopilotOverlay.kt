package com.homie.app.feature.matching.autopilot.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.feature.matching.autopilot.AutopilotAction
import com.homie.app.feature.matching.autopilot.AutopilotCatalog
import com.homie.app.feature.matching.autopilot.AutopilotState
import com.homie.app.feature.matching.autopilot.AutopilotViewModel
import com.homie.app.feature.matching.autopilot.SpeechInput
import com.homie.app.feature.matching.autopilot.title

private const val MIC_LABEL = "Ra lệnh bằng giọng nói"
private const val NO_RECOGNIZER = "Máy chưa hỗ trợ nhận giọng nói, bạn gõ lệnh nhé."

/**
 * Autopilot entry point for the Scaffold `floatingActionButton` slot: the mic button (only when [showMic]) and,
 * while a command is in progress or showing a result, the panel above it. The panel stays visible on any screen
 * so the user can stop a command that opened a sub-screen.
 */
@Composable
fun AutopilotOverlay(
    viewModel: AutopilotViewModel,
    showMic: Boolean,
    navigateTo: (String) -> Unit
) {
    SideEffect { viewModel.bindNavigator(navigateTo) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val speech = remember { SpeechInput(context, onText = viewModel::submit, onFailure = viewModel::onNothingHeard) }
    DisposableEffect(speech) {
        onDispose {
            speech.destroy()
            viewModel.abortListening()
        }
    }

    fun startListening() {
        if (speech.isAvailable()) {
            viewModel.onListening()
            speech.start()
        } else {
            viewModel.openTyping(NO_RECOGNIZER)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening() else viewModel.onPermissionDenied()
    }

    fun onMicTap() {
        if (state.isBusy) return
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) startListening() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(Unit) { viewModel.micRequests.collect { onMicTap() } }

    if (state == AutopilotState.Idle && !showMic) return
    val panelWidth = (LocalConfiguration.current.screenWidthDp - 32).dp
    Column(
        modifier = Modifier.width(panelWidth).imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state != AutopilotState.Idle) {
            AutopilotPanel(
                state = state,
                onMic = ::onMicTap,
                onCancelListening = {
                    speech.cancel()
                    viewModel.dismiss()
                },
                onOpenSettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                onTyping = { viewModel.openTyping() },
                onSubmit = viewModel::submit,
                onRunNow = viewModel::runNow,
                onEdit = viewModel::edit,
                onCancelPlan = viewModel::cancel,
                onStop = viewModel::stop,
                onResume = viewModel::resume,
                onRetry = viewModel::retry,
                onClose = viewModel::dismiss
            )
        }
        if (showMic) {
            FloatingActionButton(
                onClick = ::onMicTap,
                modifier = Modifier.semantics { contentDescription = MIC_LABEL }
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    Icon(Icons.Default.Mic, contentDescription = null)
                }
            }
        }
    }
}

/**
 * Observes presses on the content below without consuming them (initial pass), so screens still get the touch.
 * Used on the NavHost container to pause a running command.
 */
fun Modifier.autopilotTouchObserver(onTouch: () -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.any { it.pressed && !it.previousPressed }) onTouch()
        }
    }
}

@Composable
private fun AutopilotPanel(
    state: AutopilotState,
    onMic: () -> Unit,
    onCancelListening: () -> Unit,
    onOpenSettings: () -> Unit,
    onTyping: () -> Unit,
    onSubmit: (String) -> Unit,
    onRunNow: () -> Unit,
    onEdit: () -> Unit,
    onCancelPlan: () -> Unit,
    onStop: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.large,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Autopilot", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            when (state) {
                AutopilotState.Idle -> Unit
                AutopilotState.NeedsPermission -> {
                    Message("Homie cần quyền micro để nghe lệnh.")
                    Buttons {
                        Button(onClick = onOpenSettings) { Text("Mở cài đặt") }
                        OutlinedButton(onClick = onTyping) { Text("Gõ lệnh") }
                    }
                }
                AutopilotState.Listening -> {
                    Message("Đang nghe…")
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Buttons { OutlinedButton(onClick = onCancelListening) { Text("Hủy") } }
                }
                AutopilotState.NotHeard -> {
                    Message("Mình chưa nghe rõ, bạn nói lại nhé.")
                    Buttons {
                        Button(onClick = onMic) { Text("Nói lại") }
                        OutlinedButton(onClick = onTyping) { Text("Gõ lệnh") }
                    }
                }
                is AutopilotState.Typing -> TypedInput(state.notice, state.prefill, onSubmit, onClose)
                is AutopilotState.Planning -> {
                    Message("“${state.command}”")
                    Text("Đang lên kế hoạch…", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Buttons { OutlinedButton(onClick = onCancelPlan) { Text("Hủy") } }
                }
                is AutopilotState.PlanShown -> {
                    Message("Kế hoạch")
                    StepList(state.steps, doneCount = 0, currentIndex = null)
                    val tight = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    Buttons {
                        Button(onClick = onRunNow, contentPadding = tight) { Text("Chạy ngay", maxLines = 1) }
                        OutlinedButton(onClick = onEdit, contentPadding = tight) { Text("Sửa", maxLines = 1) }
                        OutlinedButton(onClick = onCancelPlan, contentPadding = tight) { Text("Hủy", maxLines = 1) }
                    }
                }
                is AutopilotState.Running -> {
                    Message("Bước ${state.index + 1}/${state.steps.size}: ${state.steps[state.index].title()}")
                    StepList(state.steps, doneCount = state.index, currentIndex = state.index)
                    Buttons { OutlinedButton(onClick = onStop) { Text("Dừng") } }
                }
                is AutopilotState.Paused -> {
                    Message("Đã tạm dừng vì bạn đang thao tác")
                    StepList(state.steps, doneCount = state.next, currentIndex = null)
                    Buttons {
                        Button(onClick = onResume) { Text("Tiếp tục") }
                        OutlinedButton(onClick = onStop) { Text("Dừng hẳn") }
                    }
                }
                is AutopilotState.Done -> {
                    Message("Xong")
                    StepList(state.steps, doneCount = state.steps.size, currentIndex = null)
                    CloseButton(onClose)
                }
                is AutopilotState.Stopped -> {
                    Message("Đã dừng ở bước ${state.doneCount}/${state.steps.size}")
                    StepList(state.steps, doneCount = state.doneCount, currentIndex = null)
                    CloseButton(onClose)
                }
                is AutopilotState.Failed -> {
                    Message("Bước ${state.atIndex + 1}/${state.steps.size}: ${state.steps[state.atIndex].title()}")
                    Text(state.reason, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    StepList(state.steps, doneCount = state.atIndex, currentIndex = null)
                    CloseButton(onClose)
                }
                is AutopilotState.Answered -> {
                    Message(state.text)
                    CloseButton(onClose)
                }
                AutopilotState.NotUnderstood -> {
                    Message("Mình chưa hiểu lệnh này.")
                    Text("Thử một trong các lệnh sau:", style = MaterialTheme.typography.bodySmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AutopilotCatalog.exampleCommands.forEach { example ->
                            AssistChip(onClick = { onSubmit(example) }, label = { Text(example) })
                        }
                    }
                    CloseButton(onClose)
                }
                AutopilotState.NoAi -> {
                    Message("Autopilot cần kết nối AI (chưa có API key).")
                    CloseButton(onClose)
                }
                is AutopilotState.AiError -> {
                    Message("Không kết nối được AI, thử lại nhé.")
                    Buttons {
                        Button(onClick = onRetry) { Text("Thử lại") }
                        OutlinedButton(onClick = onClose) { Text("Đóng") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Buttons(content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { content() }
}

@Composable
private fun CloseButton(onClose: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onClose) { Text("Đóng") }
    }
}

@Composable
private fun StepList(steps: List<AutopilotAction>, doneCount: Int, currentIndex: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        steps.forEachIndexed { index, step ->
            val mark = when {
                index == currentIndex -> "▶"
                index < doneCount -> "✓"
                else -> "•"
            }
            Text("$mark ${step.title()}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TypedInput(notice: String?, prefill: String, onSubmit: (String) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable(prefill) { mutableStateOf(prefill) }
    val canSubmit = text.isNotBlank()
    notice?.let { Message(it) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Ví dụ: mở lịch hẹn") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { if (canSubmit) onSubmit(text) })
    )
    Buttons {
        Button(onClick = { onSubmit(text) }, enabled = canSubmit) { Text("Chạy") }
        OutlinedButton(onClick = onClose) { Text("Đóng") }
    }
}
