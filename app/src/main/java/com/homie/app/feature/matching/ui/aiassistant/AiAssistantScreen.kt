package com.homie.app.feature.matching.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.AiChatMessage
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.data.AiReplySource
import kotlinx.coroutines.delay

@Composable
fun AiAssistantScreen(onBack: () -> Unit) {
    val viewModel: AiAssistantViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AiAssistantContent(
        state = state,
        onBack = onBack,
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
    onRevealFinished: (String) -> Unit = {}
) {
    var confirmClear by remember { mutableStateOf(false) }
    val canClear = state.messages.isNotEmpty() && !state.isTyping
    HomieScaffold(
        title = "Trợ lý AI Homie",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        contentWindowInsets = WindowInsets.systemBars,
        actions = {
            if (canClear) {
                HomieIconGlassButton(
                    onClick = { confirmClear = true },
                    contentDescription = "Xoá lịch sử",
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    ) { padding ->
        val error = state.errorMessage
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            error != null -> ErrorState(error, onRetry, Modifier.padding(padding))
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding()
            ) {
                if (state.isDemo) DemoBanner()
                Box(modifier = Modifier.weight(1f)) {
                    if (state.messages.isEmpty() && !state.isTyping) {
                        AssistantWelcome(onSuggestion = onInputChange)
                    } else {
                        MessageList(state, onRevealFinished)
                    }
                }
                ChatInputBar(
                    value = state.input,
                    onValueChange = onInputChange,
                    placeholder = "Nhập câu hỏi…",
                    canSend = state.canSend,
                    onSend = onSend
                )
            }
        }
    }
    if (confirmClear) {
        HomieConfirmDialog(
            title = "Xoá lịch sử trò chuyện?",
            message = "Toàn bộ cuộc trò chuyện với trợ lý sẽ bị xoá.",
            confirmLabel = "Xoá",
            dismissLabel = "Giữ lại",
            isDestructive = true,
            onConfirm = {
                onClear()
                confirmClear = false
            },
            onDismiss = { confirmClear = false }
        )
    }
}

private val SUGGESTED_QUESTIONS = listOf(
    "Giá phòng ghép ở Quận 7 khoảng bao nhiêu?",
    "Làm sao bắt chuyện với bạn ở ghép mới?",
    "Nên thoả thuận gì trước khi ở chung?"
)

@Composable
private fun DemoBanner() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Chế độ Demo: câu trả lời mẫu, chưa kết nối AI thật.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

/** Empty conversation: say what the assistant is for and offer ready-made glass prompt chips. */
@Composable
private fun AssistantWelcome(onSuggestion: (String) -> Unit) {
    val tokens = HomieTheme.tokens
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(tokens.accentGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = Color.White
            )
        }
        Text(
            text = "Mình có thể giúp gì cho bạn?",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Hỏi mình về khu vực, giá phòng hoặc cách làm quen bạn ở ghép nhé!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        SUGGESTED_QUESTIONS.forEach { question ->
            HomieGlassCard(
                onClick = { onSuggestion(question) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp)
            ) {
                Text(
                    text = question,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MessageList(state: AiAssistantUiState, onRevealFinished: (String) -> Unit) {
    val listState = rememberLazyListState()
    val tokens = HomieTheme.tokens
    val count = state.messages.size + if (state.isTyping) 1 else 0
    LaunchedEffect(count) {
        if (count > 0) listState.animateScrollToItem(count - 1)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(state.messages, key = { it.id }) { message ->
            val isUser = message.role == "user"
            val shape = bubbleShape(isUser)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                if (isUser) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .clip(shape)
                            .background(tokens.accentGradient)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                } else {
                    Surface(
                        shape = shape,
                        color = tokens.glassSurfaceElevated,
                        border = BorderStroke(1.dp, tokens.glassBorder),
                        shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
                        modifier = Modifier.widthIn(max = 300.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            sourceLabel(state.replySources[message.id])?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (message.id == state.revealingId) {
                                RevealedText(message.content) { onRevealFinished(message.id) }
                            } else {
                                Text(
                                    text = message.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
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

/** Three dots that pulse in turn inside a frosted glass pill while the assistant is answering. */
@Composable
private fun TypingIndicator() {
    val transition = rememberInfiniteTransition(label = "typing")
    HomieGlassPill(elevated = true) {
        Row(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .semantics { contentDescription = "Homie đang trả lời" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(3) { index ->
                val alpha by transition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 600),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(index * 200)
                    ),
                    label = "dot$index"
                )
                Box(
                    Modifier
                        .size(7.dp)
                        .alpha(alpha)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
            Text(
                text = "Homie đang trả lời",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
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
        text = words.take(shown.coerceAtLeast(1)).joinToString(" "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface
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
        HomieAuroraBackground {
            AiAssistantContent(
                state = AiAssistantUiState(isLoading = false, messages = previewMessages(), isTyping = true),
                onBack = {}, onInputChange = {}, onSend = {}, onClear = {}, onRetry = {}, onMessageShown = {}
            )
        }
    }
}
