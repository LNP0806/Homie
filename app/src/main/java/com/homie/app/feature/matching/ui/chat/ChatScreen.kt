package com.homie.app.feature.matching.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.foundation.layout.Row
import com.homie.app.feature.matching.call.CallOutcome
import com.homie.app.feature.matching.call.CallType
import com.homie.app.feature.matching.call.callLogText
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.EmptyStateAction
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
    val callViewModel: CallViewModel = hiltViewModel()
    val callButtonsViewModel: ChatCallViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val callButtons by callButtonsViewModel.buttons.collectAsStateWithLifecycle()
    val callMessage by callViewModel.message.collectAsStateWithLifecycle()

    var pendingType by remember { mutableStateOf(CallType.VOICE) }
    val gate = rememberCallPermissionGate { result ->
        val type = if (pendingType == CallType.VIDEO && result.useCamera) CallType.VIDEO else CallType.VOICE
        callViewModel.startCall(callButtons.conversationId, callButtons.peerId, type, result.notice)
    }
    ChatContent(
        state = state.copy(userMessage = state.userMessage ?: callMessage),
        showCallButtons = callButtons.visible,
        onCall = { video ->
            if (callViewModel.ensureCallsAvailable()) {
                pendingType = if (video) CallType.VIDEO else CallType.VOICE
                gate(video)
            }
        },
        onInputChange = viewModel::onInputChange,
        onSend = viewModel::send,
        onRecall = viewModel::recall,
        onRetry = viewModel::retry,
        onMessageShown = {
            viewModel.onMessageShown()
            callViewModel.onMessageShown()
        },
        onBack = onBack,
        onOpenAppointments = { onNavigate(HomieRoutes.APPOINTMENTS) },
        onOpenProfile = { uid -> onNavigate(HomieRoutes.userCompatibility(uid)) }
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
    onOpenAppointments: () -> Unit,
    showCallButtons: Boolean = false,
    onCall: (video: Boolean) -> Unit = {},
    onOpenProfile: (String) -> Unit = {}
) {
    MatchingScaffold(
        title = state.title.ifBlank { "Trò chuyện" },
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            if (state.errorMessage == null && !state.isLoading) {
                if (showCallButtons) {
                    IconButton(onClick = { onCall(false) }) {
                        Icon(Icons.Default.Call, contentDescription = "Gọi thoại")
                    }
                    IconButton(onClick = { onCall(true) }) {
                        Icon(Icons.Default.Videocam, contentDescription = "Gọi video")
                    }
                }
                IconButton(onClick = onOpenAppointments) {
                    Icon(Icons.Default.Event, contentDescription = "Hẹn xem phòng")
                }
            }
        }
    ) { padding ->
        val error = state.errorMessage
        val unmatchedId = state.unmatchedUserId
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            unmatchedId != null -> EmptyState(
                message = "Bạn cần ghép đôi trước khi nhắn tin với người này.",
                action = EmptyStateAction("Xem hồ sơ & Ghép đôi") { onOpenProfile(unmatchedId) },
                modifier = Modifier.padding(padding)
            )
            error != null -> ErrorState(error, onRetry, Modifier.padding(padding))
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (state.messages.isEmpty()) {
                        EmptyState(message = "Hai bạn đã ghép đôi. Gửi lời chào đầu tiên nhé!")
                    } else {
                        MessageList(state, onRecall, Modifier.fillMaxSize())
                    }
                }
                ChatInputBar(
                    value = state.input,
                    onValueChange = onInputChange,
                    placeholder = "Nhập tin nhắn",
                    canSend = state.canSend,
                    onSend = onSend
                )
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
            if (message.type == "call") {
                CallLogRow(message)
                return@items
            }
            MessageBubble(
                message = message,
                isMine = message.senderId == state.currentUserId,
                canRecall = state.canRecall(message),
                onRecall = { onRecall(message.id) }
            )
        }
    }
}

/** Centred row for a finished call ("Cuộc gọi thoại · 3:12", "Cuộc gọi video nhỡ", "Đã từ chối", "Máy bận"). */
@Composable
private fun CallLogRow(message: ChatMessage) {
    val callType = message.callType ?: CallType.VOICE
    val outcome = message.callOutcome
    val text = if (outcome != null) callLogText(callType, outcome, message.callDurationSec) else message.content
    val missed = outcome == CallOutcome.MISSED || outcome == CallOutcome.DECLINED || outcome == CallOutcome.BUSY
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when {
                        missed -> Icons.AutoMirrored.Filled.CallMissed
                        callType == CallType.VIDEO -> Icons.Default.Videocam
                        else -> Icons.Default.Call
                    },
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp),
                    tint = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(message: ChatMessage, isMine: Boolean, canRecall: Boolean, onRecall: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart) {
        Box {
            val interactionModifier = if (canRecall) {
                Modifier.combinedClickable(onClick = {}, onLongClick = { menuOpen = true })
            } else {
                Modifier
            }
            Surface(
                shape = bubbleShape(isMine),
                color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .then(interactionModifier)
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
