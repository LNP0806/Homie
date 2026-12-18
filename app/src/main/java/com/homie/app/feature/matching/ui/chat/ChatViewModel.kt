package com.homie.app.feature.matching.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val session: SessionRepository,
    private val repository: ChatRepository
) : ViewModel() {

    /** Route argument `conversationId`, see `HomieRoutes.CHAT`. */
    private val conversationId: String = savedStateHandle.get<String>("conversationId").orEmpty()

    /** Route argument `userId` of `HomieRoutes.CHAT_WITH`; the conversation is then resolved from it. */
    private val otherUserId: String? = savedStateHandle.get<String>("userId")

    /** Conversation id resolved for one signed-in uid; a failed resolution is not cached, so retry() tries again. */
    private var resolved: Pair<String, String>? = null

    /** Resolves the id once per uid (the repository call may be a transaction); throws on failure or self-chat. */
    private suspend fun resolveConversationId(uid: String): String {
        resolved?.takeIf { it.first == uid }?.let { return it.second }
        check(otherUserId != uid) { SELF_CHAT_MESSAGE }
        val id = otherUserId?.let { repository.getOrCreateConversation(uid, it) } ?: conversationId
        resolved = uid to id
        return id
    }

    private data class Local(val input: String = "", val userMessage: String? = null)

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<ChatUiState> =
        combine(session.userIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(ChatUiState(isLoading = false, errorMessage = NOT_SIGNED_IN_MESSAGE))
                } else {
                    flow {
                        val id = resolveConversationId(uid)
                        emitAll(combine(
                            repository.conversation(id, uid),
                            repository.messages(id),
                            local
                        ) { info, messages, l ->
                        if (info == null) {
                            ChatUiState(isLoading = false, errorMessage = "Không tìm thấy cuộc trò chuyện")
                        } else {
                            ChatUiState(
                                isLoading = false,
                                title = info.otherUser?.displayName ?: info.conversation.title.ifBlank { "Trò chuyện" },
                                currentUserId = uid,
                                messages = messages,
                                input = l.input,
                                userMessage = l.userMessage
                            )
                        }
                        })
                    }.catch { emit(ChatUiState(isLoading = false, errorMessage = it.message ?: "Không tải được dữ liệu")) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatUiState())

    fun onInputChange(text: String) = local.update { it.copy(input = text) }

    fun send() {
        val uid = session.currentUserIdOrNull() ?: return
        val text = local.value.input
        if (text.isBlank()) return
        viewModelScope.launch {
            val result = try {
                repository.send(resolveConversationId(uid), uid, text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppResult.Error(e.message ?: "Không gửi được tin nhắn")
            }
            when (result) {
                is AppResult.Success -> local.update { it.copy(input = "") }
                is AppResult.Error -> local.update { it.copy(userMessage = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun recall(messageId: String) {
        val uid = session.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            val result = try {
                repository.recall(resolveConversationId(uid), messageId, uid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppResult.Error(e.message ?: "Không thu hồi được tin nhắn")
            }
            if (result is AppResult.Error) local.update { it.copy(userMessage = result.message) }
        }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }
}

private const val SELF_CHAT_MESSAGE = "Không thể nhắn tin cho chính mình"
