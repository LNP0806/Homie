package com.homie.app.feature.coliving.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Chore
import com.homie.app.feature.coliving.data.ChoreRepository
import com.homie.app.feature.coliving.data.HouseholdRepository
import com.homie.app.feature.coliving.domain.ChoreRotator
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
import java.time.YearMonth
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChoresViewModel @Inject constructor(
    private val session: SessionRepository,
    private val householdRepository: HouseholdRepository,
    private val choreRepository: ChoreRepository
) : ViewModel() {

    private data class Local(
        val selectedDayOfWeek: Int? = null,
        val showCreateDialog: Boolean = false,
        val completingChore: Chore? = null,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<ChoresUiState> =
        combine(session.colivingUserIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(ChoresUiState(isLoading = false, errorMessage = COLIVING_NOT_SIGNED_IN))
                } else {
                    householdRepository.observeHousehold(uid).flatMapLatest { snapshot ->
                        if (snapshot == null) {
                            flowOf(ChoresUiState(isLoading = false, currentUserId = uid))
                        } else {
                            combine(
                                choreRepository.observeChores(snapshot.household.id),
                                choreRepository.observeLogs(snapshot.household.id),
                                local
                            ) { chores, logs, l ->
                                val leaderboard = ChoreRotator.monthlyLeaderboard(
                                    logs = logs,
                                    members = snapshot.members,
                                    targetMonth = YearMonth.now()
                                )
                                ChoresUiState(
                                    isLoading = false,
                                    currentUserId = uid,
                                    household = snapshot.household,
                                    members = snapshot.members,
                                    chores = chores,
                                    logs = logs,
                                    leaderboard = leaderboard,
                                    selectedDayOfWeek = l.selectedDayOfWeek,
                                    showCreateDialog = l.showCreateDialog,
                                    completingChore = l.completingChore,
                                    userMessage = l.userMessage
                                )
                            }
                        }
                    }.catch {
                        emit(
                            ChoresUiState(
                                isLoading = false,
                                errorMessage = it.message ?: "Không tải được lịch việc nhà"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChoresUiState())

    fun selectDay(dayOfWeek: Int?) = local.update { it.copy(selectedDayOfWeek = dayOfWeek) }

    fun openCreateDialog() = local.update { it.copy(showCreateDialog = true) }

    fun dismissCreateDialog() = local.update { it.copy(showCreateDialog = false) }

    fun openCompleteDialog(chore: Chore) = local.update { it.copy(completingChore = chore) }

    fun dismissCompleteDialog() = local.update { it.copy(completingChore = null) }

    private var inFlight = false

    fun createChore(title: String, dayOfWeek: Int, rotationOrder: List<String>) {
        val hid = uiState.value.household?.id ?: return
        if (inFlight) return
        inFlight = true
        viewModelScope.launch {
            try {
                when (val res = choreRepository.createChore(hid, title, dayOfWeek, rotationOrder)) {
                    is AppResult.Success -> local.update {
                        it.copy(showCreateDialog = false, userMessage = "Đã thêm việc nhà ${res.data.title}")
                    }
                    is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }

    fun deleteChore(choreId: String) {
        val hid = uiState.value.household?.id ?: return
        if (inFlight) return
        inFlight = true
        viewModelScope.launch {
            try {
                when (val res = choreRepository.deleteChore(hid, choreId)) {
                    is AppResult.Success -> local.update { it.copy(userMessage = "Đã xoá việc nhà") }
                    is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }

    fun completeChore(chore: Chore, proofImageUrl: String?) {
        val state = uiState.value
        val hid = state.household?.id ?: return
        val completedBy = state.currentUserId.ifBlank { session.currentUserIdOrNull().orEmpty() }
        if (completedBy.isBlank() || inFlight) return
        inFlight = true
        viewModelScope.launch {
            try {
                when (val res = choreRepository.completeChore(hid, chore.id, completedBy, proofImageUrl)) {
                    is AppResult.Success -> {
                        val nextName = state.members.firstOrNull { it.uid == res.data.assignedUserId }?.displayName
                            ?: "thành viên kế tiếp"
                        local.update {
                            it.copy(
                                completingChore = null,
                                userMessage = "Đã hoàn thành! Lượt tiếp theo giao cho $nextName."
                            )
                        }
                    }
                    is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }

    fun remindChore(chore: Chore) {
        val assigneeName = uiState.value.members.firstOrNull { it.uid == chore.assignedUserId }?.displayName
            ?: "thành viên"
        local.update { it.copy(userMessage = "Đã gửi nhắc việc \"${chore.title}\" tới $assigneeName") }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }
}
