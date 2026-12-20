package com.homie.app.feature.matching.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.MatchRepository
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
class MatchesViewModel @Inject constructor(
    private val session: SessionRepository,
    private val repository: MatchRepository
) : ViewModel() {

    private data class Local(val tab: MatchesTab = MatchesTab.MATCHED, val userMessage: String? = null)

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<MatchesUiState> =
        combine(session.userIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(MatchesUiState(isLoading = false, errorMessage = NOT_SIGNED_IN_MESSAGE))
                } else {
                    combine(
                        repository.matches(uid),
                        repository.receivedRequests(uid),
                        repository.sentRequests(uid),
                        local
                    ) { matches, received, sent, l ->
                        MatchesUiState(
                            isLoading = false,
                            selectedTab = l.tab,
                            matches = matches,
                            received = received,
                            sent = sent,
                            userMessage = l.userMessage
                        )
                    }.catch { emit(MatchesUiState(isLoading = false, errorMessage = it.message ?: "Không tải được dữ liệu")) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MatchesUiState())

    fun selectTab(tab: MatchesTab) = local.update { it.copy(tab = tab) }

    fun accept(requestId: String) = execute { uid -> repository.acceptRequest(uid, requestId) }

    fun decline(requestId: String) = execute { uid -> repository.declineRequest(uid, requestId) }

    fun withdraw(requestId: String) = execute { uid -> repository.withdrawRequest(uid, requestId) }

    fun unmatch(matchId: String) = execute { uid -> repository.unmatch(uid, matchId) }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }

    private var inFlight = false

    private fun execute(command: suspend (String) -> AppResult<*>) {
        val uid = session.currentUserIdOrNull() ?: return
        if (inFlight) return
        inFlight = true
        viewModelScope.launch {
            try {
                val result = command(uid)
                if (result is AppResult.Error) local.update { it.copy(userMessage = result.message) }
            } finally {
                inFlight = false
            }
        }
    }
}
