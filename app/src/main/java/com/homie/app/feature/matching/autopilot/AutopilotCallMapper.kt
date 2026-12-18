package com.homie.app.feature.matching.autopilot

/** A function call returned by the model, with its arguments flattened to strings. */
data class AutopilotCall(val name: String, val args: Map<String, String?>)

/** Turns the model's function calls (or text) into a [PlanResult]; shared by the REST and Firebase planners. */
object AutopilotCallMapper {

    fun map(calls: List<AutopilotCall>, text: String? = null): PlanResult {
        val steps = calls.mapNotNull { call ->
            when (call.name) {
                AutopilotCatalog.FUNCTION_NAVIGATE -> {
                    val id = call.args[AutopilotCatalog.ARG_SCREEN]
                    AutopilotCatalog.find(id)?.let { AutopilotAction.Navigate(it.id, it.route, it.label) }
                        ?: AutopilotAction.Rejected(id?.takeIf { it.isNotBlank() } ?: call.name, AutopilotCatalog.REJECTED_REASON)
                }
                AutopilotCatalog.FUNCTION_ANSWER ->
                    call.args[AutopilotCatalog.ARG_TEXT]?.trim()?.takeIf { it.isNotEmpty() }?.let(AutopilotAction::Answer)
                else -> AutopilotAction.Rejected(call.name, AutopilotCatalog.REJECTED_REASON)
            }
        }
        if (steps.isNotEmpty()) return PlanResult.Planned(steps)
        val answer = text?.trim()?.takeIf { it.isNotEmpty() && calls.isEmpty() }
        return if (answer != null) PlanResult.Planned(listOf(AutopilotAction.Answer(answer))) else PlanResult.NotUnderstood
    }
}
