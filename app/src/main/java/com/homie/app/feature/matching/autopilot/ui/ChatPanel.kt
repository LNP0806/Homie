package com.homie.app.feature.matching.autopilot.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.autopilot.AutopilotRun
import com.homie.app.feature.matching.autopilot.AutopilotViewModel
import com.homie.app.feature.matching.autopilot.ChatChip
import com.homie.app.feature.matching.autopilot.ChatEntry
import com.homie.app.feature.matching.autopilot.ConfirmState
import com.homie.app.feature.matching.autopilot.RobotMood
import kotlinx.coroutines.delay

const val ROBOT_LABEL = "Mở trò chuyện với Homie AI"

private val greetingChips = listOf(
    "mở ghép đôi rồi thích người đầu tiên",
    "phòng Quận 3 giá bao nhiêu?",
    "lướt 2 người"
)

/**
 * The autopilot's layer over the app content: the robot button on the tabs, the floating glass chat sheet over the
 * lower half of the screen, or the collapsed glass pill. The screen above the panel stays visible and touchable.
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
            RobotButton(
                mood = mood,
                onClick = viewModel::openPanel,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 12.dp)
            )
        }
        collapsed -> CollapsedPill(
            run = run,
            mood = mood,
            onExpand = viewModel::expand,
            onStop = viewModel::stop,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 12.dp)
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
private fun CollapsedPill(
    run: AutopilotRun,
    mood: RobotMood,
    onExpand: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = HomieTheme.tokens
    Surface(
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = tokens.glassSurfaceElevated,
        border = BorderStroke(1.dp, tokens.glassBorder),
        shadowElevation = if (tokens.isDark) 4.dp else 10.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp),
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
                Text(
                    text = runLabel(run) ?: "Homie AI",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (run.isBusy && run !is AutopilotRun.Stopping) {
                TextButton(onClick = onStop) {
                    Text("Dừng", color = MaterialTheme.colorScheme.error)
                }
            }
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
    val tokens = HomieTheme.tokens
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
    val canSend = input.isNotBlank() && !run.isBusy

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .heightIn(min = 240.dp, max = 380.dp),
        shape = RoundedCornerShape(26.dp),
        color = tokens.glassSurfaceElevated,
        border = BorderStroke(1.dp, tokens.glassBorder),
        shadowElevation = if (tokens.isDark) 8.dp else 14.dp
    ) {
        Column {
            // Frosted Glass Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomieRobot(headerMood, 32.dp)
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Homie AI",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                HomieGlassPill(
                    onClick = onCollapse,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Text(
                        text = "Thu nhỏ",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                HomieIconGlassButton(
                    onClick = onClose,
                    contentDescription = "Đóng",
                    size = 36.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            HorizontalDivider(color = tokens.glassBorderOuter)

            // Messages & Live Steps
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (entries.isEmpty() && !run.isBusy) {
                    item(key = "greeting") {
                        AssistantBubble(
                            text = "Chào bạn, mình là Homie AI. Bạn gõ yêu cầu hoặc câu hỏi, mình sẽ làm giúp ngay.",
                            chips = greetingChips.map { ChatChip(it) },
                            avatarMood = mood,
                            onChip = { input = it.message }
                        )
                    }
                }
                items(entries, key = { it.id }) { entry ->
                    when (entry) {
                        is ChatEntry.User -> UserBubble(entry.text)
                        is ChatEntry.Assistant -> AssistantBubble(
                            text = entry.text,
                            chips = entry.chips,
                            avatarMood = RobotMood.IDLE,
                            onChip = { onSend(it.message) }
                        )
                        is ChatEntry.Step -> StepLine(
                            step = entry,
                            canUndo = !run.isBusy,
                            onUndo = { onUndo(entry.id) }
                        )
                        is ChatEntry.Confirm -> ConfirmCard(
                            card = entry,
                            onConfirm = { onConfirm(entry.id) },
                            onDismiss = { onDismiss(entry.id) }
                        )
                        is ChatEntry.Status -> Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (entry.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
                if (run.isBusy) item(key = "run") { RunStatus(run, onCancel, onStop, onResume) }
            }

            HorizontalDivider(color = tokens.glassBorderOuter)

            // Frosted Glass Input Capsule + Ocean Gradient Send Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    color = tokens.glassSurface,
                    border = BorderStroke(1.dp, tokens.glassBorderOuter)
                ) {
                    TextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "Nhập lệnh hoặc câu hỏi…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit() }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .alpha(if (canSend) 1f else 0.42f)
                        .clip(CircleShape)
                        .background(tokens.accentGradient)
                        .clickable(enabled = canSend, role = Role.Button, onClick = ::submit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Gửi",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    val tokens = HomieTheme.tokens
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp))
                .background(tokens.accentGradient)
                .padding(horizontal = 13.dp, vertical = 9.dp)
        ) {
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantBubble(text: String, chips: List<ChatChip>, avatarMood: RobotMood, onChip: (ChatChip) -> Unit) {
    val tokens = HomieTheme.tokens
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        HomieRobot(avatarMood, 28.dp)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 280.dp)) {
            Surface(
                shape = RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp),
                color = tokens.glassSurface,
                border = BorderStroke(1.dp, tokens.glassBorder)
            ) {
                Text(
                    text = text,
                    modifier = Modifier
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (chips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    chips.forEach { chip ->
                        HomieGlassPill(
                            onClick = { onChip(chip) },
                            containerColor = tokens.glassSurface,
                            borderColor = tokens.glassBorderOuter
                        ) {
                            Text(
                                text = chip.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmCard(
    card: ChatEntry.Confirm,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val open = card.state == ConfirmState.PENDING || card.state == ConfirmState.FAILED
    HomieGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 36.dp),
        shape = RoundedCornerShape(18.dp),
        elevated = true,
        borderColor = tokens.glassBorder,
        shadowElevation = if (tokens.isDark) 2.dp else 4.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = card.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (card.note.isNotEmpty()) {
                Text(
                    text = card.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (card.state == ConfirmState.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            if (card.state == ConfirmState.SENDING) {
                Text(
                    text = "Đang gửi…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (open) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HomieGradientButton(
                        text = if (card.state == ConfirmState.FAILED) "Gửi lại" else "Gửi",
                        onClick = onConfirm,
                        shape = RoundedCornerShape(14.dp)
                    )
                    HomieGlassButton(
                        text = "Hủy",
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepLine(step: ChatEntry.Step, canUndo: Boolean, onUndo: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = step.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (step.undoable && canUndo) {
            TextButton(onClick = onUndo) {
                Text("Hoàn tác", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun RunStatus(run: AutopilotRun, onCancel: () -> Unit, onStop: () -> Unit, onResume: () -> Unit) {
    val tokens = HomieTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 36.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (run) {
            is AutopilotRun.Planning -> {
                Text("Đang hiểu yêu cầu…", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                CompactGlassActionPill(label = "Hủy", onClick = onCancel)
            }
            is AutopilotRun.Running -> {
                Text(
                    text = "AI đang làm… Bước ${run.step + 1}/${run.total}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                CompactGlassActionPill(label = "Dừng", onClick = onStop)
            }
            is AutopilotRun.Paused -> {
                Text(
                    text = "Đã tạm dừng vì bạn đang thao tác",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.accentGradient)
                        .clickable(role = Role.Button, onClick = onResume)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Tiếp tục", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
                CompactGlassActionPill(label = "Dừng hẳn", onClick = onStop)
            }
            is AutopilotRun.Stopping -> Text("Đang dừng…", style = MaterialTheme.typography.bodyMedium)
            AutopilotRun.Idle -> Unit
        }
    }
}

@Composable
private fun CompactGlassActionPill(label: String, onClick: () -> Unit) {
    val tokens = HomieTheme.tokens
    HomieGlassPill(
        onClick = onClick,
        containerColor = tokens.glassSurface,
        borderColor = tokens.glassBorderOuter
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}
