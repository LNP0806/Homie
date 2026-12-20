package com.homie.app.feature.matching.autopilot

/** Admin writes; only offered when the signed-in user's role is admin, always on a card that names the target. */
sealed interface AdminRequest : ModuleRequest {
    /** [target] is a listing title or a person's name as typed; [reason] is only used by [AdminKind.REJECT_KYC]. */
    data class Act(val kind: AdminKind, val target: String, val reason: String = "") : AdminRequest {
        fun asCommand(fullName: String): String = when (kind) {
            AdminKind.HIDE_LISTING -> "ẩn tin bị báo cáo «$fullName»"
            AdminKind.UNHIDE_LISTING -> "hiện lại tin «$fullName»"
            AdminKind.APPROVE_KYC -> "duyệt KYC của $fullName"
            AdminKind.REJECT_KYC -> "từ chối KYC của $fullName vì $reason"
            AdminKind.GRANT_ADMIN -> "cấp quyền admin cho $fullName"
            AdminKind.REVOKE_ADMIN -> "thu hồi quyền admin của $fullName"
            AdminKind.HIDE_PROFILE -> "ẩn hồ sơ của $fullName"
        }
    }
}

enum class AdminKind(val id: String) {
    HIDE_LISTING("hide_listing"),
    UNHIDE_LISTING("unhide_listing"),
    APPROVE_KYC("approve_kyc"),
    REJECT_KYC("reject_kyc"),
    GRANT_ADMIN("grant_admin"),
    REVOKE_ADMIN("revoke_admin"),
    HIDE_PROFILE("hide_profile");

    val aboutListing: Boolean get() = this == HIDE_LISTING || this == UNHIDE_LISTING

    companion object {
        fun byId(id: String?): AdminKind? = entries.firstOrNull { it.id == id?.trim() }
    }
}

object AdminMapper {
    const val ARG_TARGET = "target"
    const val ARG_REASON = "reason"

    const val DELETE_REFUSAL = "Xoá người dùng thì mình không làm thay được. Bạn tự thao tác ở màn Quản lý nhé."

    private fun Map<String, String?>.text(name: String): String? = this[name]?.trim()?.takeIf { it.isNotEmpty() }

    fun map(args: Map<String, String?>): AutopilotAction {
        val rawKind = args[AutopilotTools.ARG_KIND]?.trim()?.lowercase().orEmpty()
        if (rawKind.contains("delete") || rawKind.contains("remove") || rawKind.contains("xoa")) return AutopilotAction.Answer(DELETE_REFUSAL)
        val kind = AdminKind.byId(rawKind) ?: return AutopilotAction.Rejected("admin_action", AutopilotCatalog.REJECTED_STEP_REASON)
        val target = args.text(ARG_TARGET) ?: return AutopilotAction.Answer(if (kind.aboutListing) "Bạn muốn nói tin nào (tiêu đề tin)?" else "Bạn muốn nói người nào?")
        return AutopilotAction.Module(AdminRequest.Act(kind, target, args.text(ARG_REASON).orEmpty()))
    }
}
