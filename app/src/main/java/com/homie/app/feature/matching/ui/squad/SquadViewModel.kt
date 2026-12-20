package com.homie.app.feature.matching.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.SquadRepository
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
class SquadViewModel @Inject constructor(
    private val session: SessionRepository,
    private val repository: SquadRepository,
    private val matches: MatchRepository
) : ViewModel() {

    private data class Local(val dialog: CreateSquadState? = null, val userMessage: String? = null)

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<SquadUiState> =
        combine(session.userIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(SquadUiState(isLoading = false, errorMessage = NOT_SIGNED_IN_MESSAGE))
                } else {
                    combine(repository.squads(uid), matches.matches(uid), local) { squads, matched, l ->
                        SquadUiState(
                            isLoading = false,
                            squads = squads,
                            partners = matched.map { it.otherUser },
                            createDialog = l.dialog,
                            userMessage = l.userMessage
                        )
                    }.catch { emit(SquadUiState(isLoading = false, errorMessage = it.message ?: "Không tải được dữ liệu")) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SquadUiState())

    fun openCreateDialog() = local.update { it.copy(dialog = CreateSquadState()) }

    fun dismissCreateDialog() = local.update { it.copy(dialog = null) }

    fun toggleMember(userId: String) = local.update { l -> l.copy(dialog = l.dialog?.toggled(userId)) }

    private var inFlight = false

    fun create(name: String) {
        val uid = session.currentUserIdOrNull() ?: return
        val dialog = local.value.dialog ?: return
        if (inFlight) return
        inFlight = true
        viewModelScope.launch {
            try {
                when (val result = repository.create(uid, name, dialog.selectedIds)) {
                    is AppResult.Success -> local.update { it.copy(dialog = null, userMessage = "Đã tạo nhóm") }
                    is AppResult.Error -> local.update { l -> l.copy(dialog = l.dialog?.copy(error = result.message)) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }

    fun pinListing(squadId: String, listingId: String) =
        execute { uid -> repository.pinListing(uid, squadId, listingId) }

    fun vote(squadId: String, listingId: String) =
        execute { uid -> repository.vote(uid, squadId, listingId) }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }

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
