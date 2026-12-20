package com.homie.app.feature.matching.autopilot

/** Phòng chung, Chia chi phí, Việc nhà and Thỏa thuận writes for the household the user belongs to. */
sealed interface ColivingRequest : ModuleRequest {
    /** [amountVnd] stays null when the amount could not be read, so the guard asks for it. Blank [payer] = the user. */
    data class AddExpense(val title: String, val amountVnd: Long?, val payer: String, val splitWith: List<String>) : ColivingRequest {
        fun asCommand(payerName: String): String =
            "thêm khoản chi $title ${SearchFilterMapper.formatVnd(amountVnd ?: 0)}đ do $payerName trả" +
                if (splitWith.isEmpty()) " chia đều" else " chia cho ${splitWith.joinToString(", ")}"
    }

    /** Pay off (or collect) the debt between the user and [person]. */
    data class Settle(val person: String) : ColivingRequest {
        fun asCommand(fullName: String) = "thanh toán nợ với $fullName"
    }

    data class AddChore(val title: String, val assignee: String, val dayOfWeek: Int?) : ColivingRequest {
        fun asCommand(fullName: String) =
            "thêm việc nhà $title cho $fullName" + (dayOfWeek?.let { " vào ${ColivingMapper.dayLabel(it).lowercase()}" } ?: "")
    }

    /** Blank [chore] = the user's only open chore. */
    data class CompleteChore(val chore: String) : ColivingRequest {
        fun asCommand(title: String) = "hoàn thành việc nhà «$title»"
    }

    data class AddNote(val text: String) : ColivingRequest
    data class AddShopping(val item: String, val quantity: String) : ColivingRequest

    /** Light and reversible: runs at once. [checked] is the state the user wants. */
    data class ToggleShopping(val item: String, val checked: Boolean) : ColivingRequest {
        fun asCommand(title: String) = (if (checked) "đánh dấu đã mua " else "bỏ đánh dấu đã mua ") + "«$title»"
    }

    data class VotePoll(val poll: String, val option: String) : ColivingRequest {
        fun asCommand(question: String) = "bình chọn «$question» chọn «$option»"
    }

    data object SignAgreement : ColivingRequest
}

enum class ColivingKind(val id: String) {
    ADD_EXPENSE("add_expense"),
    SETTLE_DEBT("settle_debt"),
    ADD_CHORE("add_chore"),
    COMPLETE_CHORE("complete_chore"),
    ADD_NOTE("add_note"),
    ADD_SHOPPING("add_shopping"),
    TOGGLE_SHOPPING("toggle_shopping"),
    VOTE_POLL("vote_poll"),
    SIGN_AGREEMENT("sign_agreement");

    companion object {
        fun byId(id: String?): ColivingKind? = entries.firstOrNull { it.id == id?.trim() }
    }
}

/** Turns the model's loose arguments into a [ColivingRequest]; missing details become a question. */
object ColivingMapper {
    const val ARG_TITLE = "title"
    const val ARG_AMOUNT = "amount"
    const val ARG_PAYER = "payer"
    const val ARG_SPLIT_WITH = "split_with"
    const val ARG_PERSON = "person"
    const val ARG_DAY = "day_of_week"
    const val ARG_TEXT = "text"
    const val ARG_ITEM = "item"
    const val ARG_QUANTITY = "quantity"
    const val ARG_CHECKED = "checked"
    const val ARG_POLL = "poll"
    const val ARG_OPTION = "option"

    private val listSplit = Regex("""\s*(?:,|;|/|\bva\b|\band\b)\s*""")

    private fun Map<String, String?>.text(name: String): String? = this[name]?.trim()?.takeIf { it.isNotEmpty() }

    fun map(args: Map<String, String?>): AutopilotAction {
        val kind = ColivingKind.byId(args[AutopilotTools.ARG_KIND])
            ?: return AutopilotAction.Rejected("coliving_action", AutopilotCatalog.REJECTED_STEP_REASON)
        fun ask(text: String) = AutopilotAction.Answer(text)
        val request: ColivingRequest = when (kind) {
            ColivingKind.ADD_EXPENSE -> {
                val title = args.text(ARG_TITLE) ?: return ask("Khoản chi này là gì (ví dụ tiền điện, tiền wifi)?")
                ColivingRequest.AddExpense(title, args.text(ARG_AMOUNT)?.let(::parseAmount), args.text(ARG_PAYER).orEmpty(), splitList(args.text(ARG_SPLIT_WITH)))
            }
            ColivingKind.SETTLE_DEBT ->
                ColivingRequest.Settle(args.text(ARG_PERSON) ?: return ask("Bạn muốn thanh toán nợ với ai?"))
            ColivingKind.ADD_CHORE -> {
                val title = args.text(ARG_TITLE) ?: return ask("Việc nhà này là việc gì (ví dụ đổ rác, lau sàn)?")
                val day = args.text(ARG_DAY)?.toDoubleOrNull()?.takeIf { it % 1.0 == 0.0 }?.toInt()?.takeIf { it in 1..7 }
                ColivingRequest.AddChore(title, args.text(ARG_PERSON).orEmpty(), day)
            }
            ColivingKind.COMPLETE_CHORE -> ColivingRequest.CompleteChore(args.text(ARG_TITLE).orEmpty())
            ColivingKind.ADD_NOTE -> ColivingRequest.AddNote(args.text(ARG_TEXT) ?: return ask("Bạn muốn ghi chú gì cho cả phòng?"))
            ColivingKind.ADD_SHOPPING ->
                ColivingRequest.AddShopping(args.text(ARG_ITEM) ?: return ask("Bạn muốn thêm món gì vào danh sách mua sắm?"), args.text(ARG_QUANTITY) ?: "1")
            ColivingKind.TOGGLE_SHOPPING ->
                ColivingRequest.ToggleShopping(
                    args.text(ARG_ITEM) ?: return ask("Bạn muốn đánh dấu món nào trong danh sách mua sắm?"),
                    args.text(ARG_CHECKED)?.lowercase() != "false"
                )
            ColivingKind.VOTE_POLL ->
                ColivingRequest.VotePoll(args.text(ARG_POLL).orEmpty(), args.text(ARG_OPTION) ?: return ask("Bạn chọn phương án nào?"))
            ColivingKind.SIGN_AGREEMENT -> ColivingRequest.SignAgreement
        }
        return AutopilotAction.Module(request)
    }

    /** An expense amount: a bare number below 1000 is ambiguous (600 đồng? 600k?), so it is not read and the user is asked. */
    fun parseAmount(raw: String): Long? {
        val bare = raw.foldVi().replace("vnd", "").replace("dong", "").trim()
        if (bare.toDoubleOrNull()?.let { it < 1000 } == true) return null
        return SearchFilterMapper.parseVnd(raw)
    }

    private fun splitList(raw: String?): List<String> = raw?.split(listSplit)?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

    fun dayLabel(day: Int): String = if (day == 7) "Chủ nhật" else "Thứ ${day + 1}"

    /** The expense category a title most likely belongs to. */
    fun category(title: String): String {
        val t = title.foldVi()
        return when {
            "dien" in t.split(' ') -> com.homie.app.feature.coliving.data.ExpenseCategory.ELECTRICITY
            "nuoc" in t.split(' ') -> com.homie.app.feature.coliving.data.ExpenseCategory.WATER
            "wifi" in t || "internet" in t || "mang" in t.split(' ') -> com.homie.app.feature.coliving.data.ExpenseCategory.WIFI
            "thue" in t || "tien nha" in t || "rent" in t -> com.homie.app.feature.coliving.data.ExpenseCategory.RENT
            "mua" in t.split(' ') || "gia dung" in t -> com.homie.app.feature.coliving.data.ExpenseCategory.SUPPLIES
            else -> com.homie.app.feature.coliving.data.ExpenseCategory.OTHER
        }
    }

    fun categoryLabel(category: String): String = when (category) {
        com.homie.app.feature.coliving.data.ExpenseCategory.ELECTRICITY -> "Điện"
        com.homie.app.feature.coliving.data.ExpenseCategory.WATER -> "Nước"
        com.homie.app.feature.coliving.data.ExpenseCategory.WIFI -> "Wifi"
        com.homie.app.feature.coliving.data.ExpenseCategory.RENT -> "Tiền thuê"
        com.homie.app.feature.coliving.data.ExpenseCategory.SUPPLIES -> "Đồ dùng"
        else -> "Khác"
    }
}
