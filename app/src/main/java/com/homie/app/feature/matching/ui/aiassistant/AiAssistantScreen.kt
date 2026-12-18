package com.homie.app.feature.matching.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.AiChatMessage
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.data.AiReplySource
import kotlinx.coroutines.delay

@Composable
fun AiAssistantScreen(onBack: () -> Unit, onVoiceCommand: (() -> Unit)? = null) {
    val viewModel: AiAssistantViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AiAssistantContent(
        state = state,
        onBack = onBack,
        onVoiceCommand = onVoiceCommand,
        onInputChange = viewModel::onInputChange,
        onSend = viewModel::send,
        onClear = viewModel::clearHistory,
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown,
        onRevealFinished = viewModel::onRevealFinished
    )
}

@Composable
fun AiAssistantContent(
    state: AiAssistantUiState,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onClear: () -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit,
    onRevealFinished: (String) -> Unit = {},
    onVoiceCommand: (() -> Unit)? = null
) {
    var confirmClear by remember { mutableStateOf(false) }
    MatchingScaffold(
        title = "Trợ lý AI Homie",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            if (onVoiceCommand != null) {
                IconButton(onClick = onVoiceCommand) {
                    Icon(Icons.Default.Mic, contentDescription = "Ra lệnh bằng giọng nói")
                }
            }
            IconButton(onClick = { confirmClear = true }, enabled = state.messages.isNotEmpty() && !state.isTyping) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Xoá lịch sử")
            }
        }
    ) { padding ->
        val error = state.errorMessage
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            error != null -> ErrorState(error, onRetry, Modifier.padding(padding))
            else -> Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                Box(modifier = Modifier.weight(1f)) {
                    if (state.messages.isEmpty() && !state.isTyping) {
                        EmptyState(message = "Hỏi mình về khu vực, giá phòng hoặc cách làm quen bạn ở ghép nhé!")
                    } else {
                        MessageList(state, onRevealFinished)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.input,
                        onValueChange = onInputChange,
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Nhập câu hỏi") },
                        maxLines = 4
                    )
                    IconButton(onClick = onSend, enabled = state.canSend) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gửi")
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Xoá lịch sử trò chuyện?") },
            text = { Text("Toàn bộ cuộc trò chuyện với trợ lý sẽ bị xoá.") },
            confirmButton = {
                Button(onClick = {
                    onClear()
                    confirmClear = false
                }) { Text("Xoá") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Giữ lại") } }
        )
    }
}

@Composable
private fun MessageList(state: AiAssistantUiState, onRevealFinished: (String) -> Unit) {
    val listState = rememberLazyListState()
    val count = state.messages.size + if (state.isTyping) 1 else 0
    LaunchedEffect(count) {
        if (count > 0) listState.animateScrollToItem(count - 1)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(state.messages, key = { it.id }) { message ->
            val isUser = message.role == "user"
            Box(Modifier.fillMaxWidth(), contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.widthIn(max = 300.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!isUser) {
                            sourceLabel(state.replySources[message.id])?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!isUser && message.id == state.revealingId) {
                            RevealedText(message.content) { onRevealFinished(message.id) }
                        } else {
                            Text(message.content, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        if (state.isTyping) {
            item {
                TypingIndicator()
            }
        }
    }
}

/** Label under an assistant bubble; null (no label) when the source is unknown. */
private fun sourceLabel(source: AiReplySource?): String? = when (source) {
    AiReplySource.GEMINI -> "Gemini"
    AiReplySource.MOCK -> "Ngoại tuyến · câu trả lời mẫu"
    null -> null
}

/** Three dots that pulse in turn while the assistant is answering. */
@Composable
private fun TypingIndicator() {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        modifier = Modifier.semantics { contentDescription = "Homie đang trả lời" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.2f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 600),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * 200)
                ),
                label = "dot$index"
            )
            Box(
                Modifier.size(8.dp).alpha(alpha)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
            )
        }
        Text(
            "Homie đang trả lời",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

/** Shows [text] word by word; total time grows with length and is capped at [MAX_REVEAL_MS]. */
@Composable
private fun RevealedText(text: String, onFinished: () -> Unit) {
    val words = remember(text) { text.split(' ') }
    var shown by remember(text) { mutableIntStateOf(0) }
    LaunchedEffect(text) {
        val perWord = (text.length * 12L).coerceIn(300L, MAX_REVEAL_MS) / words.size.coerceAtLeast(1)
        while (shown < words.size) {
            shown++
            delay(perWord)
        }
        onFinished()
    }
    Text(
        words.take(shown.coerceAtLeast(1)).joinToString(" "),
        style = MaterialTheme.typography.bodyMedium
    )
}

private const val MAX_REVEAL_MS = 2_000L

private fun previewMessages() = listOf(
    AiChatMessage(id = "1", role = "user", content = "Quận 7 giá phòng bao nhiêu?"),
    AiChatMessage(id = "2", role = "assistant", content = "Phòng ghép ở Quận 7 thường khoảng 2,5 - 4 triệu/người/tháng.")
)

@Preview(name = "AI light", showBackground = true)
@Preview(name = "AI dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AiAssistantContentPreview() {
    HomieTheme {
        Surface {
            AiAssistantContent(
                state = AiAssistantUiState(isLoading = false, messages = previewMessages(), isTyping = true),
                onBack = {}, onInputChange = {}, onSend = {}, onClear = {}, onRetry = {}, onMessageShown = {}
            )
        }
    }
}
