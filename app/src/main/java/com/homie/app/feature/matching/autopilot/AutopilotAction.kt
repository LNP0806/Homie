package com.homie.app.feature.matching.autopilot

/** One step of an autopilot plan, already checked against the catalog. */
sealed interface AutopilotAction {
    /** Opens the screen [screenId] (a catalog id) at [route]; [label] is its Vietnamese name. */
    data class Navigate(val screenId: String, val route: String, val label: String) : AutopilotAction

    /** A short text answer; changes no screen. */
    data class Answer(val text: String) : AutopilotAction

    /** A call the app refuses to run (unknown function or screen); it fails at its own index when reached. */
    data class Rejected(val name: String, val reason: String) : AutopilotAction
}

/** Text shown for a step in the plan list and the "Bước k/n" line. */
fun AutopilotAction.title(): String = when (this) {
    is AutopilotAction.Navigate -> "Mở $label"
    is AutopilotAction.Answer -> text
    is AutopilotAction.Rejected -> "Bước không hợp lệ"
}

/** Outcome of asking the planner to turn a command into steps. */
sealed interface PlanResult {
    data class Planned(val steps: List<AutopilotAction>) : PlanResult
    data object NotUnderstood : PlanResult

    /** No AI backend is available (FAKE mode without an API key). */
    data object NoAi : PlanResult

    /** The request failed, timed out or the response could not be read. */
    data object Failed : PlanResult
}

/** Turns a command into a plan. Implementations never throw to the caller for network or parse errors. */
fun interface AutopilotPlanner {
    suspend fun plan(command: String): PlanResult
}

/** Used when no AI backend exists: every command is [PlanResult.NoAi]. */
class UnavailableAutopilotPlanner : AutopilotPlanner {
    override suspend fun plan(command: String): PlanResult = PlanResult.NoAi
}
