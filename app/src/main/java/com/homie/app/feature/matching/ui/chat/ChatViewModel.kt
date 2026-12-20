package com.homie.app.feature.matching.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.firestore.friendlyMessage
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

    private data class Local(
        val input: String = "",
        val isSending: Boolean = false,
        val userMessage: String? = null
    )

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
                        // Gate messages(id) on the conversation existing, otherwise Firestore rules
                        // reject the subcollection listener with PERMISSION_DENIED for unmatched pairs.
                        emitAll(
                            repository.conversation(id, uid).flatMapLatest { info ->
                                if (info == null) {
                                    if (!otherUserId.isNullOrBlank()) {
                                        flowOf(
                                            ChatUiState(
                                                isLoading = false,
                                                unmatchedUserId = otherUserId,
                                                errorMessage = "Bạn cần ghép đôi trước khi nhắn tin với người này"
                                            )
                                        )
                                    } else {
                                        flowOf(ChatUiState(isLoading = false, errorMessage = "Không tìm thấy cuộc trò chuyện"))
                                    }
                                } else {
                                    combine(repository.messages(id), local) { messages, l ->
                                        ChatUiState(
                                            isLoading = false,
                                            title = info.otherUser?.displayName ?: info.conversation.title.ifBlank { "Trò chuyện" },
                                            currentUserId = uid,
                                            messages = messages,
                                            input = l.input,
                                            isSending = l.isSending,
                                            userMessage = l.userMessage
                                        )
                                    }
                                }
                            }
                        )
                    }.catch { err ->
                        emit(
                            ChatUiState(
                                isLoading = false,
                                errorMessage = friendlyMessage(err) ?: err.message ?: "Không tải được dữ liệu"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatUiState())

    fun onInputChange(text: String) = local.update { it.copy(input = text) }

    fun send() {
        val uid = session.currentUserIdOrNull() ?: return
        val current = local.value
        val text = current.input
        if (text.isBlank() || current.isSending) return
        viewModelScope.launch {
            local.update { it.copy(isSending = true) }
            val result = try {
                repository.send(resolveConversationId(uid), uid, text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppResult.Error(friendlyMessage(e) ?: e.message ?: "Không gửi được tin nhắn")
            }
            when (result) {
                is AppResult.Success -> local.update {
                    it.copy(
                        isSending = false,
                        input = if (it.input == text) "" else it.input
                    )
                }
                is AppResult.Error -> local.update { it.copy(isSending = false, userMessage = result.message) }
                AppResult.Loading -> local.update { it.copy(isSending = false) }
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
                AppResult.Error(friendlyMessage(e) ?: e.message ?: "Không thu hồi được tin nhắn")
            }
            if (result is AppResult.Error) local.update { it.copy(userMessage = result.message) }
        }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }
}

private const val SELF_CHAT_MESSAGE = "Không thể nhắn tin cho chính mình"
