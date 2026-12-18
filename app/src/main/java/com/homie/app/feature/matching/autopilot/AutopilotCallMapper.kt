package com.homie.app.feature.matching.autopilot

/** A function call returned by the model, with its arguments flattened to strings. */
data class AutopilotCall(val name: String, val args: Map<String, String?>)

/** Turns the model's function calls (or text) into a [PlanResult]; shared by the REST and Firebase planners. */
object AutopilotCallMapper {

    fun map(calls: List<AutopilotCall>, text: String? = null): PlanResult {
        val steps = calls.flatMap { call ->
            when (call.name) {
                AutopilotCatalog.FUNCTION_NAVIGATE -> {
                    val id = call.args[AutopilotCatalog.ARG_SCREEN]
                    listOf(
                        AutopilotCatalog.find(id)?.let { AutopilotAction.Navigate(it.id, it.route, it.label) }
                            ?: AutopilotAction.Rejected(id?.takeIf { it.isNotBlank() } ?: call.name, AutopilotCatalog.REJECTED_REASON)
                    )
                }
                AutopilotCatalog.FUNCTION_ANSWER ->
                    listOfNotNull(call.args[AutopilotCatalog.ARG_TEXT]?.trim()?.takeIf { it.isNotEmpty() }?.let(AutopilotAction::Answer))
                AutopilotTools.EXPLORER_ACTION -> explorerSteps(call)
                AutopilotTools.SCROLL -> {
                    val direction = AutopilotTools.directionNames[call.args[AutopilotTools.ARG_DIRECTION]?.trim()]
                    listOf(direction?.let(AutopilotAction::Scroll) ?: rejectedStep(call.name))
                }
                AutopilotTools.GO_BACK -> listOf(AutopilotAction.Back)
                else -> listOf(rejectedStep(call.name))
            }
        }
        if (steps.isNotEmpty()) return PlanResult.Planned(steps)
        val answer = text?.trim()?.takeIf { it.isNotEmpty() && calls.isEmpty() }
        return if (answer != null) PlanResult.Planned(listOf(AutopilotAction.Answer(answer))) else PlanResult.NotUnderstood
    }

    private fun rejectedStep(name: String) = AutopilotAction.Rejected(name, AutopilotCatalog.REJECTED_STEP_REASON)

    /** `count` 1..10 (absent = 1) expands into that many steps; anything else is one rejected step. */
    private fun explorerSteps(call: AutopilotCall): List<AutopilotAction> {
        val kind = AutopilotTools.actionNames[call.args[AutopilotTools.ARG_ACTION]?.trim()]
            ?: return listOf(rejectedStep(call.name))
        val raw = call.args[AutopilotTools.ARG_COUNT]?.trim()?.takeIf { it.isNotEmpty() }
        val count = if (raw == null) 1 else raw.toDoubleOrNull()?.takeIf { it % 1.0 == 0.0 }?.toInt()
        if (count == null || count !in 1..AutopilotTools.MAX_COUNT) return listOf(rejectedStep(call.name))
        return List(count) { AutopilotAction.ExplorerAct(kind) }
    }
}
