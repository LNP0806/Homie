package com.homie.app.feature.matching.autopilot

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the autopilot panel shows. */
sealed interface AutopilotState {
    data object Idle : AutopilotState
    data object NeedsPermission : AutopilotState
    data object Listening : AutopilotState
    data object NotHeard : AutopilotState

    /** Typed input; [notice] explains why (e.g. no speech recognizer); [prefill] holds the command being edited. */
    data class Typing(val notice: String? = null, val prefill: String = "") : AutopilotState

    /** The command (spoken transcript or typed text) is being turned into steps. */
    data class Planning(val command: String) : AutopilotState

    /** The plan is visible; it starts by itself after the plan window unless the user acts. */
    data class PlanShown(val steps: List<AutopilotAction>, val command: String) : AutopilotState

    /** Step [index] has just started (navigation is instant); steps before it are done. */
    data class Running(val steps: List<AutopilotAction>, val index: Int) : AutopilotState

    /** Paused before step [next]; steps before it are done. */
    data class Paused(val steps: List<AutopilotAction>, val next: Int) : AutopilotState
    data class Done(val steps: List<AutopilotAction>) : AutopilotState
    data class Stopped(val steps: List<AutopilotAction>, val doneCount: Int) : AutopilotState
    data class Failed(val steps: List<AutopilotAction>, val atIndex: Int, val reason: String) : AutopilotState
    data class Answered(val text: String) : AutopilotState
    data object NotUnderstood : AutopilotState
    data object NoAi : AutopilotState
    data class AiError(val command: String) : AutopilotState

    /** A command is being planned or executed: new submits are ignored and the mic shows busy. */
    val isBusy: Boolean get() = this is Planning || this is PlanShown || this is Running || this is Paused
}

/**
 * Single-flight state machine: plans a command, then runs its steps one at a time with a gap between them.
 * Only [navigate] touches the app; steps never call screen ViewModels.
 */
class AutopilotController(
    private val planner: AutopilotPlanner,
    private val scope: CoroutineScope,
    private val navigate: (String) -> Unit,
    private val stepGapMs: Long = STEP_GAP_MS,
    private val planWindowMs: Long = PLAN_WINDOW_MS
) {
    private val _state = MutableStateFlow<AutopilotState>(AutopilotState.Idle)
    val state: StateFlow<AutopilotState> = _state.asStateFlow()

    private var job: Job? = null
    private var lastCommand: String? = null
    private var pauseRequested = false

    /** Bumped by every submit and cancel so a plan that arrives after a cancel is discarded. */
    private var generation = 0

    /** Plans and runs [command]. Ignored when blank or while another command is in progress. */
    fun submit(command: String) {
        val text = command.trim()
        if (text.isEmpty() || _state.value.isBusy) return
        lastCommand = text
        pauseRequested = false
        val mine = ++generation
        _state.value = AutopilotState.Planning(text)
        job = scope.launch {
            val result = try {
                planner.plan(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                PlanResult.Failed
            }
            if (mine != generation) return@launch
            when (result) {
                is PlanResult.Planned -> onPlanned(result.steps, text)
                PlanResult.NotUnderstood -> _state.value = AutopilotState.NotUnderstood
                PlanResult.NoAi -> _state.value = AutopilotState.NoAi
                PlanResult.Failed -> _state.value = AutopilotState.AiError(text)
            }
        }
    }

    /** Resends the last command after an AI error. */
    fun retry() {
        val current = _state.value
        if (current is AutopilotState.AiError) {
            _state.value = AutopilotState.Idle
            submit(current.command)
        }
    }

    /** Opens a non-busy panel state (listening, permission needed, typed input...). */
    fun show(state: AutopilotState) {
        if (!_state.value.isBusy) _state.value = state
    }

    /** Closes the panel from any non-busy state. */
    fun dismiss() {
        if (!_state.value.isBusy) _state.value = AutopilotState.Idle
    }

    /** "Dừng" / "Dừng hẳn": the remaining steps never run and the current screen stays. */
    fun stop() {
        val steps: List<AutopilotAction>
        val done: Int
        when (val s = _state.value) {
            is AutopilotState.Running -> { steps = s.steps; done = s.index + 1 }
            is AutopilotState.Paused -> { steps = s.steps; done = s.next }
            is AutopilotState.Planning, is AutopilotState.PlanShown -> { cancel(); return }
            else -> return
        }
        job?.cancel()
        pauseRequested = false
        _state.value = AutopilotState.Stopped(steps, done)
    }

    /** "Hủy" while planning or while the plan is shown: nothing runs, a late plan is discarded. */
    fun cancel() {
        if (_state.value is AutopilotState.Planning || _state.value is AutopilotState.PlanShown) {
            generation++
            job?.cancel()
            _state.value = AutopilotState.Idle
        }
    }

    /** "Chạy ngay": starts the shown plan without waiting for the plan window. */
    fun runNow() {
        val s = _state.value as? AutopilotState.PlanShown ?: return
        job?.cancel()
        job = scope.launch { run(s.steps, 0) }
    }

    /** "Sửa": nothing runs and the typed input opens with the command. */
    fun edit() {
        val s = _state.value as? AutopilotState.PlanShown ?: return
        job?.cancel()
        _state.value = AutopilotState.Typing(prefill = s.command)
    }

    /** The overlay left composition while listening: the recognizer is gone, so leave [AutopilotState.Listening]. */
    fun abortListening() {
        if (_state.value == AutopilotState.Listening) _state.value = AutopilotState.Idle
    }

    /** A touch on screen content: pauses before the next step, only while running. */
    fun onUserTouch() {
        if (_state.value is AutopilotState.Running) pauseRequested = true
    }

    fun resume() {
        val s = _state.value as? AutopilotState.Paused ?: return
        pauseRequested = false
        job = scope.launch { run(s.steps, s.next) }
    }

    private suspend fun onPlanned(steps: List<AutopilotAction>, command: String) {
        if (steps.all { it is AutopilotAction.Answer }) {
            _state.value = AutopilotState.Answered(steps.joinToString("\n") { (it as AutopilotAction.Answer).text })
        } else {
            _state.value = AutopilotState.PlanShown(steps, command)
            delay(planWindowMs)
            run(steps, 0)
        }
    }

    private suspend fun run(steps: List<AutopilotAction>, from: Int) {
        for (i in from until steps.size) {
            if (pauseRequested) {
                _state.value = AutopilotState.Paused(steps, i)
                return
            }
            _state.value = AutopilotState.Running(steps, i)
            when (val step = steps[i]) {
                is AutopilotAction.Navigate -> navigate(step.route)
                is AutopilotAction.Answer -> Unit
                is AutopilotAction.Rejected -> {
                    _state.value = AutopilotState.Failed(steps, i, step.reason)
                    return
                }
            }
            if (i < steps.lastIndex) delay(stepGapMs)
        }
        pauseRequested = false
        _state.value = AutopilotState.Done(steps)
    }

    companion object {
        const val STEP_GAP_MS = 600L
        const val PLAN_WINDOW_MS = 2_000L
    }
}
