package com.homie.app.feature.matching.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.identity.data.PrivacyRepository
import com.homie.app.feature.matching.call.CALLS_NEED_SERVER_MESSAGE
import com.homie.app.feature.matching.call.CallControls
import com.homie.app.feature.matching.call.CallManager
import com.homie.app.feature.matching.call.CallState
import com.homie.app.feature.matching.call.StartCallResult
import com.homie.app.feature.matching.call.WebRtcEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Thin view of [CallManager] for the call screens; the manager owns every rule. */
@HiltViewModel
class CallViewModel @Inject constructor(
    private val manager: CallManager,
    private val session: SessionRepository,
    private val privacy: PrivacyRepository
) : ViewModel() {

    init {
        manager.start()
    }

    val state: StateFlow<CallState> = manager.state
    val controls: StateFlow<CallControls> = manager.controls
    val answerRequested: StateFlow<Boolean> = manager.answerRequested
    fun consumeAnswerRequest() = manager.consumeAnswerRequest()

    /**
     * True when a call may be placed. Otherwise the reason is shown at once, before any permission prompt
     * (FAKE mode has no server to call through).
     */
    fun ensureCallsAvailable(): Boolean {
        if (manager.callsAvailable) return true
        message.value = CALLS_NEED_SERVER_MESSAGE
        return false
    }

    /** Message for a snackbar on the call screen, e.g. the result of a report. */
    val message = MutableStateFlow<String?>(null)

    val engine: WebRtcEngine? get() = manager.activeEngine

    /** Places a call; a refusal (FAKE mode, not signed in) is shown through [message]. */
    fun startCall(conversationId: String, peerId: String, type: String, notice: String? = null) {
        viewModelScope.launch {
            val result = manager.startCall(conversationId, peerId, type, notice)
            if (result is StartCallResult.Failed) message.value = result.message
        }
    }

    fun accept(withVideo: Boolean, notice: String? = null) = viewModelScope.launch { manager.accept(withVideo, notice) }
    fun decline() = viewModelScope.launch { manager.decline() }
    fun hangUp() = viewModelScope.launch { manager.hangUp() }
    fun toggleMute() = manager.toggleMute()
    fun toggleSpeaker() = manager.toggleSpeaker()
    fun toggleCamera() = manager.toggleCamera()
    fun flipCamera() = manager.flipCamera()
    fun dismiss() = manager.dismiss()
    fun onMessageShown() = message.update { null }

    /** Reports the other person, then ends the call ("Báo cáo (kết thúc cuộc gọi)"). */
    fun report() {
        val shown = state.value.sessionOrNull() ?: return
        val me = session.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            val result = privacy.reportUser(me, shown.peer.uid, "Báo cáo trong cuộc gọi", "")
            message.value = if (result is AppResult.Error) result.message else "Đã gửi báo cáo"
            manager.hangUp()
        }
    }

    /** Blocks the other person; [CallManager] ends the call when it sees the block (reason Blocked). */
    fun block() {
        val shown = state.value.sessionOrNull() ?: return
        val me = session.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            val result = privacy.blockUser(me, shown.peer.uid, shown.peer.name, "Chặn trong cuộc gọi")
            if (result is AppResult.Error) message.value = result.message
        }
    }
}

private fun CallState.sessionOrNull() = when (this) {
    CallState.Idle -> null
    is CallState.Outgoing -> session
    is CallState.Incoming -> session
    is CallState.Connecting -> session
    is CallState.Connected -> session
    is CallState.Ended -> session
}
