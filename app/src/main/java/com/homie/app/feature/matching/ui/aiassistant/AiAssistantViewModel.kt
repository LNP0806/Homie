package com.homie.app.feature.matching.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.AiAssistantRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AiAssistantViewModel @Inject constructor(
    private val session: SessionRepository,
    private val repository: AiAssistantRepository
) : ViewModel() {

    private data class Local(val input: String = "", val isTyping: Boolean = false, val userMessage: String? = null)

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<AiAssistantUiState> =
        combine(session.userIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(AiAssistantUiState(isLoading = false, errorMessage = NOT_SIGNED_IN_MESSAGE))
                } else {
                    combine(repository.history(uid), local) { messages, l ->
                        AiAssistantUiState(
                            isLoading = false,
                            messages = messages,
                            input = l.input,
                            isTyping = l.isTyping,
                            isDemo = repository.isDemo,
                            userMessage = l.userMessage
                        )
                    }.catch { emit(AiAssistantUiState(isLoading = false, errorMessage = it.message ?: "Không tải được dữ liệu")) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AiAssistantUiState())

    fun onInputChange(text: String) = local.update { it.copy(input = text) }

    fun send() {
        val uid = session.currentUserIdOrNull() ?: return
        val current = local.value
        if (current.input.isBlank() || current.isTyping) return
        val question = current.input
        local.update { it.copy(input = "", isTyping = true) }
        viewModelScope.launch {
            val result = repository.ask(uid, question)
            local.update {
                it.copy(isTyping = false, userMessage = (result as? AppResult.Error)?.message)
            }
        }
    }

    fun clearHistory() {
        val uid = session.currentUserIdOrNull() ?: return
        viewModelScope.launch { repository.clearHistory(uid) }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }
}
