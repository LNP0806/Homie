package com.homie.app.feature.matching.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.model.ChatMessage
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.navigation.HomieRoutes

/**
 * The conversation id is read by [ChatViewModel] from the route's SavedStateHandle,
 * so [conversationId] is only kept to leave the navigation call site unchanged.
 */
@Composable
fun ChatScreen(
    @Suppress("UNUSED_PARAMETER") conversationId: String,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val viewModel: ChatViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ChatContent(
        state = state,
        onInputChange = viewModel::onInputChange,
        onSend = viewModel::send,
        onRecall = viewModel::recall,
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown,
        onBack = onBack,
        onOpenAppointments = { onNavigate(HomieRoutes.APPOINTMENTS) }
    )
}

@Composable
fun ChatContent(
    state: ChatUiState,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onRecall: (String) -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit,
    onBack: () -> Unit,
    onOpenAppointments: () -> Unit
) {
    MatchingScaffold(
        title = state.title.ifBlank { "Trò chuyện" },
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            if (state.errorMessage == null && !state.isLoading) {
                TextButton(onClick = onOpenAppointments) { Text("Hẹn xem phòng") }
            }
        }
    ) { padding ->
        val error = state.errorMessage
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            error != null -> ErrorState(error, onRetry, Modifier.padding(padding))
            else -> Column(modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
                MessageList(state, onRecall, Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.input,
                        onValueChange = onInputChange,
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Nhập tin nhắn") },
                        maxLines = 4
                    )
                    IconButton(onClick = onSend, enabled = state.canSend) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gửi")
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageList(state: ChatUiState, onRecall: (String) -> Unit, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(state.messages, key = { it.id }) { message ->
            MessageBubble(
                message = message,
                isMine = message.senderId == state.currentUserId,
                canRecall = state.canRecall(message),
                onRecall = { onRecall(message.id) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(message: ChatMessage, isMine: Boolean, canRecall: Boolean, onRecall: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .combinedClickable(onClick = {}, onLongClick = { if (canRecall) menuOpen = true })
        ) {
            if (message.isRecalled) {
                Text(
                    RECALLED_MESSAGE_TEXT,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic
                )
            } else {
                Text(message.content, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Thu hồi") },
                onClick = {
                    menuOpen = false
                    onRecall()
                }
            )
        }
    }
}

private fun previewMessages() = listOf(
    ChatMessage(id = "1", senderId = "demo_huy", content = "Chào bạn!", createdAt = 1),
    ChatMessage(id = "2", senderId = DEMO_USER_ID, content = "Chào Huy, cuối tuần đi xem phòng nhé?", createdAt = 2),
    ChatMessage(id = "3", senderId = DEMO_USER_ID, isRecalled = true, createdAt = 3)
)

@Preview(name = "Chat light", showBackground = true)
@Preview(name = "Chat dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ChatContentPreview() {
    HomieTheme {
        Surface {
            ChatContent(
                state = ChatUiState(
                    isLoading = false,
                    title = "Gia Huy",
                    currentUserId = DEMO_USER_ID,
                    messages = previewMessages(),
                    input = "Ok"
                ),
                onInputChange = {}, onSend = {}, onRecall = {}, onRetry = {},
                onMessageShown = {}, onBack = {}, onOpenAppointments = {}
            )
        }
    }
}

@Preview(name = "Chat error", showBackground = true)
@Composable
private fun ChatErrorPreview() {
    HomieTheme {
        Surface {
            ChatContent(
                state = ChatUiState(isLoading = false, errorMessage = "Không tìm thấy cuộc trò chuyện"),
                onInputChange = {}, onSend = {}, onRecall = {}, onRetry = {},
                onMessageShown = {}, onBack = {}, onOpenAppointments = {}
            )
        }
    }
}
