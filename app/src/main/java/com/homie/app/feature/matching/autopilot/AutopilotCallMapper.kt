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
                        AutopilotCatalog.find(id)?.let {
                            AutopilotAction.Navigate(it.id, it.route, it.label, call.args[AutopilotCatalog.ARG_TARGET]?.trim()?.takeIf { t -> t.isNotEmpty() })
                        }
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
                AutopilotTools.SET_SETTING -> listOf(settingStep(call))
                AutopilotTools.SEARCH_ROOMS -> listOf(searchStep(call))
                AutopilotTools.MATCHING_ACTION -> listOf(heavyStep(call))
                AutopilotTools.SELECT_TAB -> listOf(
                    TabCatalog.find(call.args[AutopilotTools.ARG_TAB])?.let { AutopilotAction.Screen(ScreenCommand.SelectTab(it)) } ?: rejectedStep(call.name)
                )
                AutopilotTools.SAVE_LISTING -> listOf(
                    when (call.args[AutopilotTools.ARG_ACTION]?.trim()) {
                        "save" -> AutopilotAction.Screen(ScreenCommand.SaveListing(true))
                        "unsave" -> AutopilotAction.Screen(ScreenCommand.SaveListing(false))
                        else -> rejectedStep(call.name)
                    }
                )
                AutopilotTools.CREATE_LISTING -> listOf(DraftMapper.createListing(call.args))
                AutopilotTools.EDIT_LISTING -> listOf(DraftMapper.editListing(call.args))
                AutopilotTools.EDIT_PROFILE -> listOf(DraftMapper.editProfile(call.args))
                AutopilotTools.COLIVING_ACTION -> listOf(ColivingMapper.map(call.args))
                AutopilotTools.SQUAD_ACTION -> listOf(SquadMapper.map(call.args))
                AutopilotTools.ADMIN_ACTION -> listOf(AdminMapper.map(call.args))
                AutopilotTools.CANNOT_DO -> listOf(
                    call.args[AutopilotTools.ARG_WHAT]?.trim()?.takeIf { it.isNotEmpty() }?.let(AutopilotAction::Unsupported)
                        ?: AutopilotAction.Unsupported(DEFAULT_WHAT)
                )
                else -> listOf(rejectedStep(call.name))
            }
        }
        if (steps.isNotEmpty()) return PlanResult.Planned(steps)
        val answer = text?.trim()?.takeIf { it.isNotEmpty() && calls.isEmpty() }
        return if (answer != null) PlanResult.Planned(listOf(AutopilotAction.Answer(answer))) else PlanResult.NotUnderstood
    }

    /** The value must fit the key: "on"/"off" for a switch, "vi"/"en" for the language; anything else is rejected. */
    private fun settingStep(call: AutopilotCall): AutopilotAction {
        val key = SettingKey.byId(call.args[AutopilotTools.ARG_SETTING]) ?: return rejectedStep(call.name)
        val value = call.args[AutopilotTools.ARG_VALUE]?.trim()?.lowercase()
        val valid = if (key.language) value == "vi" || value == "en" else value == "on" || value == "off"
        return if (valid && value != null) AutopilotAction.Screen(ScreenCommand.SetSetting(key, value)) else rejectedStep(call.name)
    }

    /** Missing details become a question to the user instead of a half-filled card. */
    private fun heavyStep(call: AutopilotCall): AutopilotAction {
        val kind = HeavyKind.byId(call.args[AutopilotTools.ARG_KIND]) ?: return rejectedStep(call.name)
        fun arg(name: String) = call.args[name]?.trim().orEmpty()
        val person = arg(AutopilotTools.ARG_PERSON)
        if (person.isEmpty()) return AutopilotAction.Answer("Bạn muốn làm việc này với ai?")
        val rating = arg(AutopilotTools.ARG_RATING).toDoubleOrNull()?.takeIf { it % 1.0 == 0.0 }?.toInt() ?: 0
        val request = HeavyRequest(
            kind, person, arg(AutopilotTools.ARG_TEXT_BODY), arg(AutopilotTools.ARG_DATE), arg(AutopilotTools.ARG_TIME),
            arg(AutopilotTools.ARG_LOCATION), rating
        )
        val missing = when (kind) {
            HeavyKind.SEND_MESSAGE -> if (request.text.isEmpty()) "Bạn muốn nhắn gì cho $person?" else null
            HeavyKind.CREATE_APPOINTMENT -> listOfNotNull(
                "ngày".takeIf { request.date.isEmpty() },
                "giờ".takeIf { request.time.isEmpty() },
                "địa điểm".takeIf { request.location.isEmpty() }
            ).takeIf { it.isNotEmpty() }?.let { "Mình cần thêm ${it.joinToString(", ")} để hẹn $person." }
            HeavyKind.WRITE_REVIEW -> if (rating !in 1..5) "Bạn chấm $person mấy sao (từ 1 đến 5)?" else null
            else -> null
        }
        return missing?.let(AutopilotAction::Answer) ?: AutopilotAction.Heavy(request)
    }

    /** A search without any filter just opens the search screen. */
    private fun searchStep(call: AutopilotCall): AutopilotAction {
        val spec = SearchFilterMapper.fromArgs(call.args)
        if (!spec.isEmpty) return AutopilotAction.Screen(ScreenCommand.SearchRooms(spec))
        val screen = AutopilotCatalog.find("search")!!
        return AutopilotAction.Navigate(screen.id, screen.route, screen.label)
    }

    private const val DEFAULT_WHAT = "làm việc này"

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
