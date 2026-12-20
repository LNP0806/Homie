package com.homie.app.feature.matching.autopilot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** Owns the [AutopilotController] and the chat panel's open/collapsed state; the host binds itself through [bindHost]. */
@HiltViewModel
class AutopilotViewModel @Inject constructor(planner: AutopilotPlanner, gateway: RepositoryMatchingGateway, drafts: RepositoryDraftGateway, modules: RepositoryModuleGateway) : ViewModel() {

    private var host: AutopilotHost? = null

    /** Delegates to the latest bound host, so the controller never holds a stale navigation controller. */
    private val hostProxy = object : AutopilotHost {
        override fun navigate(route: String) { host?.navigate(route) }
        override fun currentRoute(): String? = host?.currentRoute()
        override fun back(): Boolean = host?.back() ?: false
        override fun popTo(route: String): Boolean = host?.popTo(route) ?: false
        override suspend fun scroll(direction: ScrollDirection, onGesture: (Long) -> Unit): Boolean =
            host?.scroll(direction, onGesture) ?: false
    }

    val bus = AutopilotCommandBus()

    private val controller = AutopilotController(planner, viewModelScope, hostProxy, bus, gateway, drafts, modules)

    val entries: StateFlow<List<ChatEntry>> = controller.entries
    val run: StateFlow<AutopilotRun> = controller.run
    val mood: StateFlow<RobotMood> = controller.mood

    private val _panelOpen = MutableStateFlow(false)
    val panelOpen: StateFlow<Boolean> = _panelOpen.asStateFlow()

    private val _collapsed = MutableStateFlow(false)
    val collapsed: StateFlow<Boolean> = _collapsed.asStateFlow()

    fun bindHost(host: AutopilotHost) {
        this.host = host
    }

    fun unbindHost(host: AutopilotHost) {
        if (this.host === host) this.host = null
    }

    fun reset() {
        controller.reset()
        _panelOpen.value = false
        _collapsed.value = false
    }

    fun openPanel() {
        _panelOpen.value = true
        _collapsed.value = false
    }

    /** Closes the panel; while steps run it collapses to the pill instead so "Dừng" stays reachable. */
    fun closePanel() {
        if (run.value.isBusy) _collapsed.value = true else _panelOpen.value = false
    }

    fun collapse() {
        _collapsed.value = true
    }

    fun expand() {
        _collapsed.value = false
    }

    fun send(text: String) = controller.send(text)
    fun cancel() = controller.cancel()
    fun stop() = controller.stop()
    fun resume() = controller.resume()
    fun undo(entryId: Long) = controller.undo(entryId)
    fun confirm(entryId: Long) = controller.confirm(entryId)
    fun dismiss(entryId: Long) = controller.dismiss(entryId)
    fun onUserTouch(uptimeMillis: Long) = controller.onUserTouch(uptimeMillis)
}
