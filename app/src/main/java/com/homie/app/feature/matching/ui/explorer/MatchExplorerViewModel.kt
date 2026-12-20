package com.homie.app.feature.matching.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.SwipeAction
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
class MatchExplorerViewModel @Inject constructor(
    private val session: SessionRepository,
    private val repository: MatchRepository
) : ViewModel() {

    private data class Local(
        val canUndo: Boolean = false,
        val matchFound: MatchFound? = null,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<MatchExplorerUiState> =
        combine(session.userIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(MatchExplorerUiState(isLoading = false, errorMessage = NOT_SIGNED_IN_MESSAGE))
                } else {
                    combine(repository.candidates(uid), local) { candidates, l ->
                        MatchExplorerUiState(
                            isLoading = false,
                            candidates = candidates,
                            canUndo = l.canUndo,
                            matchFound = l.matchFound,
                            userMessage = l.userMessage
                        )
                    }.catch { emit(MatchExplorerUiState(isLoading = false, errorMessage = it.message ?: "Không tải được dữ liệu")) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MatchExplorerUiState())

    fun like() = swipe(SwipeAction.LIKE)

    fun pass() = swipe(SwipeAction.PASS)

    fun superLike() = swipe(SwipeAction.SUPER_LIKE)

    private var inFlight = false

    fun undo() {
        val uid = session.currentUserIdOrNull() ?: return
        if (inFlight) return
        inFlight = true
        viewModelScope.launch {
            try {
                when (val result = repository.undoLastSwipe(uid)) {
                    is AppResult.Success -> local.update { it.copy(canUndo = false) }
                    is AppResult.Error -> {
                        val permanent = result.message.contains("Chưa có lượt vuốt") ||
                            result.message.contains("đã ghép đôi")
                        local.update {
                            it.copy(
                                canUndo = if (permanent) false else it.canUndo,
                                userMessage = result.message
                            )
                        }
                    }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }

    fun dismissMatch() = local.update { it.copy(matchFound = null) }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }

    private fun swipe(action: String) {
        val uid = session.currentUserIdOrNull() ?: return
        val candidate = uiState.value.current ?: return
        if (inFlight) return
        inFlight = true
        viewModelScope.launch {
            try {
                when (val result = repository.swipe(uid, candidate.user.uid, action)) {
                    is AppResult.Success -> {
                        val outcome = result.data
                        local.update {
                            it.copy(
                                canUndo = !outcome.matchCreated,
                                matchFound = outcome.conversationId?.let { id ->
                                    MatchFound(candidate.user.displayName, id)
                                } ?: it.matchFound
                            )
                        }
                    }
                    is AppResult.Error -> local.update { it.copy(userMessage = result.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }
}
