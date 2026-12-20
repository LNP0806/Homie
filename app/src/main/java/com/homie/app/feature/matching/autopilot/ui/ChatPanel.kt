package com.homie.app.feature.matching.autopilot.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.feature.matching.autopilot.AutopilotRun
import com.homie.app.feature.matching.autopilot.ConfirmState
import com.homie.app.feature.matching.autopilot.AutopilotViewModel
import com.homie.app.feature.matching.autopilot.ChatChip
import com.homie.app.feature.matching.autopilot.ChatEntry
import com.homie.app.feature.matching.autopilot.RobotMood
import kotlinx.coroutines.delay

const val ROBOT_LABEL = "Mở trò chuyện với Homie AI"

private val greetingChips = listOf(
    "mở ghép đôi rồi thích người đầu tiên",
    "phòng Quận 3 giá bao nhiêu?",
    "lướt 2 người"
)

/**
 * The autopilot's layer over the app content: the robot button on the tabs, the floating chat panel over the lower
 * half of the screen, or the collapsed pill. The screen above the panel stays visible and touchable.
 */
@Composable
fun BoxScope.AutopilotLayer(viewModel: AutopilotViewModel, showRobot: Boolean) {
    val open by viewModel.panelOpen.collectAsStateWithLifecycle()
    val collapsed by viewModel.collapsed.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val run by viewModel.run.collectAsStateWithLifecycle()
    val mood by viewModel.mood.collectAsStateWithLifecycle()

    BackHandler(enabled = open && !collapsed) { viewModel.closePanel() }

    when {
        !open -> if (showRobot) {
            RobotButton(mood, viewModel::openPanel, Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 12.dp))
        }
        collapsed -> CollapsedPill(
            run = run,
            mood = mood,
            onExpand = viewModel::expand,
            onStop = viewModel::stop,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 12.dp)
        )
        else -> ChatPanel(
            entries = entries,
            run = run,
            mood = mood,
            onSend = viewModel::send,
            onCancel = viewModel::cancel,
            onStop = viewModel::stop,
            onResume = viewModel::resume,
            onUndo = viewModel::undo,
            onConfirm = viewModel::confirm,
            onDismiss = viewModel::dismiss,
            onCollapse = viewModel::collapse,
            onClose = viewModel::closePanel,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun RobotButton(mood: RobotMood, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(56.dp)
            .semantics { contentDescription = ROBOT_LABEL }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        HomieRobot(mood, 56.dp)
    }
}

@Composable
private fun CollapsedPill(run: AutopilotRun, mood: RobotMood, onExpand: () -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onExpand)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomieRobot(mood, 28.dp)
                Text(runLabel(run) ?: "Homie AI", style = MaterialTheme.typography.labelLarge)
            }
            if (run.isBusy && run !is AutopilotRun.Stopping) TextButton(onClick = onStop) { Text("Dừng") }
        }
    }
}

private fun runLabel(run: AutopilotRun): String? = when (run) {
    AutopilotRun.Idle -> null
    is AutopilotRun.Planning -> "AI đang hiểu yêu cầu…"
    is AutopilotRun.Running -> "AI đang làm… Bước ${run.step + 1}/${run.total}"
    is AutopilotRun.Paused -> "Đã tạm dừng · Bước ${run.next}/${run.total}"
    is AutopilotRun.Stopping -> "Đang dừng…"
}

@Composable
private fun ChatPanel(
    entries: List<ChatEntry>,
    run: AutopilotRun,
    mood: RobotMood,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    onStop: () -> Unit,
    onResume: () -> Unit,
    onUndo: (Long) -> Unit,
    onConfirm: (Long) -> Unit,
    onDismiss: (Long) -> Unit,
    onCollapse: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var input by rememberSaveable { mutableStateOf("") }
    var greeting by remember { mutableStateOf(RobotMood.WAVE) }
    LaunchedEffect(Unit) {
        delay(1_200)
        greeting = RobotMood.IDLE
    }
    val headerMood = if (mood != RobotMood.IDLE) mood else greeting
    val listState = rememberLazyListState()
    LaunchedEffect(entries.size, run) {
        val count = listState.layoutInfo.totalItemsCount
        if (count > 0) listState.animateScrollToItem(count - 1)
    }
    fun submit() {
        if (input.isNotBlank() && !run.isBusy) {
            onSend(input)
            input = ""
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .heightIn(min = 240.dp, max = 380.dp),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomieRobot(headerMood, 32.dp)
                Spacer(Modifier.size(8.dp))
                Text("Homie AI", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onCollapse) { Text("Thu nhỏ") }
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Đóng") }
            }
            HorizontalDivider()
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (entries.isEmpty() && !run.isBusy) {
                    item(key = "greeting") {
                        AssistantBubble(
                            "Chào bạn, mình là Homie AI. Bạn gõ yêu cầu hoặc câu hỏi, mình sẽ làm giúp ngay.",
                            greetingChips.map { ChatChip(it) },
                            mood,
                            onChip = { input = it.message }
                        )
                    }
                }
                items(entries, key = { it.id }) { entry ->
                    when (entry) {
                        is ChatEntry.User -> UserBubble(entry.text)
                        is ChatEntry.Assistant -> AssistantBubble(entry.text, entry.chips, RobotMood.IDLE, onChip = { onSend(it.message) })
                        is ChatEntry.Step -> StepLine(entry, canUndo = !run.isBusy, onUndo = { onUndo(entry.id) })
                        is ChatEntry.Confirm -> ConfirmCard(entry, onConfirm = { onConfirm(entry.id) }, onDismiss = { onDismiss(entry.id) })
                        is ChatEntry.Status -> Text(
                            entry.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (entry.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
                if (run.isBusy) item(key = "run") { RunStatus(run, onCancel, onStop, onResume) }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Nhập lệnh hoặc câu hỏi…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() })
                )
                IconButton(onClick = ::submit, enabled = input.isNotBlank() && !run.isBusy) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gửi")
                }
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Text(
                text,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantBubble(text: String, chips: List<ChatChip>, avatarMood: RobotMood, onChip: (ChatChip) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        HomieRobot(avatarMood, 28.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.widthIn(max = 280.dp)) {
            Surface(shape = RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    text,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (chips.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chips.forEach { chip -> AssistChip(onClick = { onChip(chip) }, label = { Text(chip.label) }) }
                }
            }
        }
    }
}

@Composable
private fun ConfirmCard(card: ChatEntry.Confirm, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val open = card.state == ConfirmState.PENDING || card.state == ConfirmState.FAILED
    Surface(
        modifier = Modifier.fillMaxWidth().padding(start = 36.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(card.title, style = MaterialTheme.typography.titleSmall)
            Text(card.body, style = MaterialTheme.typography.bodyMedium)
            if (card.note.isNotEmpty()) {
                Text(
                    card.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (card.state == ConfirmState.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            if (card.state == ConfirmState.SENDING) Text("Đang gửi…", style = MaterialTheme.typography.bodyMedium)
            if (open) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onConfirm) { Text(if (card.state == ConfirmState.FAILED) "Gửi lại" else "Gửi") }
                    OutlinedButton(onClick = onDismiss) { Text("Hủy") }
                }
            }
        }
    }
}

@Composable
private fun StepLine(step: ChatEntry.Step, canUndo: Boolean, onUndo: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            step.text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (step.undoable && canUndo) TextButton(onClick = onUndo) { Text("Hoàn tác") }
    }
}

@Composable
private fun RunStatus(run: AutopilotRun, onCancel: () -> Unit, onStop: () -> Unit, onResume: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 36.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (run) {
            is AutopilotRun.Planning -> {
                Text("Đang hiểu yêu cầu…", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onCancel) { Text("Hủy") }
            }
            is AutopilotRun.Running -> {
                Text("AI đang làm… Bước ${run.step + 1}/${run.total}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onStop) { Text("Dừng") }
            }
            is AutopilotRun.Paused -> {
                Text("Đã tạm dừng vì bạn đang thao tác", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Button(onClick = onResume) { Text("Tiếp tục") }
                OutlinedButton(onClick = onStop) { Text("Dừng hẳn") }
            }
            is AutopilotRun.Stopping -> Text("Đang dừng…", style = MaterialTheme.typography.bodyMedium)
            AutopilotRun.Idle -> Unit
        }
    }
}
