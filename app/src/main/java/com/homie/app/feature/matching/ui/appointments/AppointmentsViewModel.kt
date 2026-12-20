package com.homie.app.feature.matching.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.AppointmentRepository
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
class AppointmentsViewModel @Inject constructor(
    private val session: SessionRepository,
    private val repository: AppointmentRepository,
    private val matches: MatchRepository
) : ViewModel() {

    private data class Local(val dialog: CreateAppointmentDialogState? = null, val userMessage: String? = null)

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<AppointmentsUiState> =
        combine(session.userIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(AppointmentsUiState(isLoading = false, errorMessage = NOT_SIGNED_IN_MESSAGE))
                } else {
                    combine(repository.appointments(uid), matches.matches(uid), local) { items, matched, l ->
                        AppointmentsUiState(
                            isLoading = false,
                            currentUserId = uid,
                            items = items,
                            partners = matched.map { it.otherUser },
                            createDialog = l.dialog,
                            userMessage = l.userMessage
                        )
                    }.catch { emit(AppointmentsUiState(isLoading = false, errorMessage = it.message ?: "Không tải được dữ liệu")) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppointmentsUiState())

    fun openCreateDialog() = local.update { it.copy(dialog = CreateAppointmentDialogState()) }

    fun dismissCreateDialog() = local.update { it.copy(dialog = null) }

    private var inFlight = false

    /** Validates the form, then creates the appointment; the dialog stays open with a message on failure. */
    fun create(otherUserId: String?, date: String, time: String, location: String, note: String) {
        val uid = session.currentUserIdOrNull() ?: return
        if (inFlight) return
        val scheduledAt = parseAppointmentTime(date, time)
        val trimmedLocation = location.trim()
        val error = when {
            otherUserId == null -> "Vui lòng chọn người cùng đi xem phòng"
            scheduledAt == null -> "Ngày giờ không hợp lệ (dd/MM/yyyy, HH:mm)"
            trimmedLocation.isBlank() -> "Vui lòng nhập địa điểm hẹn"
            else -> null
        }
        if (error != null || otherUserId == null || scheduledAt == null) {
            local.update { it.copy(dialog = CreateAppointmentDialogState(error)) }
            return
        }
        inFlight = true
        viewModelScope.launch {
            try {
                when (val result = repository.create(uid, otherUserId, scheduledAt, trimmedLocation, note.trim())) {
                    is AppResult.Success -> local.update { it.copy(dialog = null, userMessage = "Đã tạo lịch hẹn") }
                    is AppResult.Error -> local.update { l ->
                        l.copy(dialog = l.dialog?.copy(error = result.message))
                    }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
            }
        }
    }

    fun confirm(appointmentId: String) = execute { uid -> repository.confirm(uid, appointmentId) }

    fun cancel(appointmentId: String) = execute { uid -> repository.cancel(uid, appointmentId) }

    fun complete(appointmentId: String, outcomeNote: String) =
        execute { uid -> repository.complete(uid, appointmentId, outcomeNote) }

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
