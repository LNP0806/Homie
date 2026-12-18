package com.homie.app.feature.matching.autopilot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Owns the [AutopilotController]; the host binds its `navigateTo` through [bindNavigator]. */
@HiltViewModel
class AutopilotViewModel @Inject constructor(planner: AutopilotPlanner) : ViewModel() {

    private var navigator: (String) -> Unit = {}

    private val controller = AutopilotController(planner, viewModelScope, navigate = { navigator(it) })

    val state: StateFlow<AutopilotState> = controller.state

    private val _micRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits when a screen's own mic button (AI assistant top bar) asks the overlay to start listening. */
    val micRequests: SharedFlow<Unit> = _micRequests

    fun requestMic() {
        _micRequests.tryEmit(Unit)
    }

    fun bindNavigator(navigate: (String) -> Unit) {
        navigator = navigate
    }

    fun onListening() = controller.show(AutopilotState.Listening)
    fun onPermissionDenied() = controller.show(AutopilotState.NeedsPermission)
    fun onNothingHeard() = controller.show(AutopilotState.NotHeard)
    fun openTyping(notice: String? = null) = controller.show(AutopilotState.Typing(notice))
    fun runNow() = controller.runNow()
    fun edit() = controller.edit()
    fun cancel() = controller.cancel()
    fun abortListening() = controller.abortListening()
    fun submit(command: String) = controller.submit(command)
    fun retry() = controller.retry()
    fun stop() = controller.stop()
    fun resume() = controller.resume()
    fun dismiss() = controller.dismiss()
    fun onUserTouch() = controller.onUserTouch()
}
