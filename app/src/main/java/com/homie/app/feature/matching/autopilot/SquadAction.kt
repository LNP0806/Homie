package com.homie.app.feature.matching.autopilot

/** Nhóm thuê chung writes. */
sealed interface SquadRequest : ModuleRequest {
    /** [maxMembers] is what the user said (null = not said); [members] are names of matched people to invite. */
    data class Create(val name: String, val maxMembers: Int?, val members: List<String>) : SquadRequest {
        fun asCommand(memberNames: List<String>): String =
            "tạo nhóm tên $name" + (maxMembers?.let { " tối đa $it người" } ?: "") + " gồm ${memberNames.joinToString(", ")}"
    }

    /** Blank [squad] = the user's only squad. */
    data class Pin(val listing: String, val squad: String) : SquadRequest {
        fun asCommand(title: String, squadName: String) = "ghim tin «$title» vào nhóm $squadName"
    }

    data class Vote(val listing: String, val squad: String) : SquadRequest {
        fun asCommand(title: String, squadName: String) = "bầu chọn tin «$title» trong nhóm $squadName"
    }
}

enum class SquadKind(val id: String) {
    CREATE("create_squad"),
    PIN("pin_listing"),
    VOTE("vote_listing");

    companion object {
        fun byId(id: String?): SquadKind? = entries.firstOrNull { it.id == id?.trim() }
    }
}

object SquadMapper {
    const val ARG_NAME = "name"
    const val ARG_MAX = "max_members"
    const val ARG_MEMBERS = "members"
    const val ARG_LISTING = "listing"
    const val ARG_SQUAD = "squad"

    private val listSplit = Regex("""\s*(?:,|;|/|\bva\b|\band\b)\s*""")

    private fun Map<String, String?>.text(name: String): String? = this[name]?.trim()?.takeIf { it.isNotEmpty() }

    fun map(args: Map<String, String?>): AutopilotAction {
        val kind = SquadKind.byId(args[AutopilotTools.ARG_KIND])
            ?: return AutopilotAction.Rejected("squad_action", AutopilotCatalog.REJECTED_STEP_REASON)
        val request = when (kind) {
            SquadKind.CREATE -> {
                val name = args.text(ARG_NAME) ?: return AutopilotAction.Answer("Bạn muốn đặt tên nhóm là gì?")
                val max = args.text(ARG_MAX)?.toDoubleOrNull()?.takeIf { it % 1.0 == 0.0 }?.toInt()
                SquadRequest.Create(name, max, args.text(ARG_MEMBERS)?.split(listSplit)?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty())
            }
            SquadKind.PIN -> SquadRequest.Pin(
                args.text(ARG_LISTING) ?: return AutopilotAction.Answer("Bạn muốn ghim tin nào vào nhóm (nói tiêu đề tin)?"),
                args.text(ARG_SQUAD).orEmpty()
            )
            SquadKind.VOTE -> SquadRequest.Vote(
                args.text(ARG_LISTING) ?: return AutopilotAction.Answer("Bạn muốn bầu chọn tin nào trong nhóm (nói tiêu đề tin)?"),
                args.text(ARG_SQUAD).orEmpty()
            )
        }
        return AutopilotAction.Module(request)
    }
}
