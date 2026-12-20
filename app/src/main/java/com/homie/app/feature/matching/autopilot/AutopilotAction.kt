package com.homie.app.feature.matching.autopilot

enum class ExplorerKind { LIKE, PASS, SUPER_LIKE, UNDO, OPEN_PROFILE }

enum class ScrollDirection { UP, DOWN }

/** One step of an autopilot plan, already checked against the catalog. */
sealed interface AutopilotAction {
    /** Opens the screen [screenId] (a catalog id) at [route]; [label] is its Vietnamese name. */
    data class Navigate(val screenId: String, val route: String, val label: String, val asked: String? = null) : AutopilotAction

    /** A short text answer; changes no screen. */
    data class Answer(val text: String) : AutopilotAction

    /** Acts on the card shown on the Ghép đôi screen, through that screen's own view model. */
    data class ExplorerAct(val kind: ExplorerKind) : AutopilotAction

    /** Scrolls the current screen by about one screen height. */
    data class Scroll(val direction: ScrollDirection) : AutopilotAction

    /** Same as the system Back on the current screen. */
    data object Back : AutopilotAction

    /** A command carried out by the screen at [ScreenCommand.route] (settings switch, room search). */
    data class Screen(val command: ScreenCommand) : AutopilotAction

    /** A write to Matching data; runs only after the user taps Gửi on a confirmation card. */
    data class Heavy(val request: HeavyRequest) : AutopilotAction

    /** A write of the user's own listing or profile; runs only after the user taps Gửi on a confirmation card. */
    data class Draft(val request: DraftRequest) : AutopilotAction

    /** A write in Phòng chung / Nhóm thuê chung / Admin; runs only after Gửi on a card, or at once when it is a light toggle. */
    data class Module(val request: ModuleRequest) : AutopilotAction

    /** The user asked to do something no tool can do ([what], Vietnamese); said honestly, never shown as done. */
    data class Unsupported(val what: String) : AutopilotAction

    /** A call the app refuses to run (unknown function or screen); it fails at its own index when reached. */
    data class Rejected(val name: String, val reason: String) : AutopilotAction
}

/** Text shown for a step in the plan list and the "Bước k/n" line. */
fun AutopilotAction.title(): String = when (this) {
    is AutopilotAction.Navigate -> "Mở $label"
    is AutopilotAction.Answer -> text
    is AutopilotAction.Rejected -> "Bước không hợp lệ"
    is AutopilotAction.Screen -> command.title()
    is AutopilotAction.Heavy -> request.card(request.person).first
    is AutopilotAction.Draft -> when (request) {
        is DraftRequest.CreateListing -> if (request.asDraft) "Lưu nháp tin đăng" else "Đăng tin"
        is DraftRequest.EditListing -> "Sửa tin đăng"
        is DraftRequest.EditProfile -> "Cập nhật hồ sơ"
    }
    is AutopilotAction.Module -> when (val r = request) {
        is ColivingRequest -> when (r) {
            is ColivingRequest.AddExpense -> "Thêm khoản chi ${r.title}"
            is ColivingRequest.Settle -> "Thanh toán nợ với ${r.person}"
            is ColivingRequest.AddChore -> "Thêm việc nhà ${r.title}"
            is ColivingRequest.CompleteChore -> "Hoàn thành việc nhà"
            is ColivingRequest.AddNote -> "Thêm ghi chú"
            is ColivingRequest.AddShopping -> "Thêm ${r.item} vào danh sách mua sắm"
            is ColivingRequest.ToggleShopping -> if (r.checked) "Đánh dấu đã mua ${r.item}" else "Bỏ đánh dấu ${r.item}"
            is ColivingRequest.VotePoll -> "Bình chọn"
            ColivingRequest.SignAgreement -> "Ký thỏa thuận"
        }
        is SquadRequest.Create -> "Tạo nhóm ${r.name}"
        is SquadRequest.Pin -> "Ghim tin vào nhóm"
        is SquadRequest.Vote -> "Bầu chọn tin trong nhóm"
        is AdminRequest.Act -> "Quản trị: ${r.target}"
    }
    is AutopilotAction.Unsupported -> "Chưa làm được: $what"
    is AutopilotAction.ExplorerAct -> when (kind) {
        ExplorerKind.LIKE -> "Thích người này"
        ExplorerKind.PASS -> "Bỏ qua người này"
        ExplorerKind.SUPER_LIKE -> "Siêu thích người này"
        ExplorerKind.UNDO -> "Hoàn tác"
        ExplorerKind.OPEN_PROFILE -> "Xem hồ sơ"
    }
    is AutopilotAction.Scroll -> if (direction == ScrollDirection.DOWN) "Cuộn xuống" else "Cuộn lên"
    AutopilotAction.Back -> "Quay lại"
}

/** Outcome of asking the planner to turn a command into steps. */
sealed interface PlanResult {
    data class Planned(val steps: List<AutopilotAction>) : PlanResult
    data object NotUnderstood : PlanResult

    /** No AI backend is available (FAKE mode without an API key). */
    data object NoAi : PlanResult

    /** The daily AI quota is used up (HTTP 429 / RESOURCE_EXHAUSTED); never retried. */
    data object Quota : PlanResult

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

/** Text of a screen command in the plan list. */
fun ScreenCommand.title(): String = when (this) {
    is ScreenCommand.SetSetting -> when {
        key.language -> if (value == "en") "Chuyển sang English" else "Chuyển sang Tiếng Việt"
        value == "on" -> "Bật ${key.label}"
        else -> "Tắt ${key.label}"
    }
    is ScreenCommand.SearchRooms -> "Tìm phòng theo bộ lọc"
    is ScreenCommand.SelectTab -> "Chuyển sang tab ${tab.label}"
    is ScreenCommand.SaveListing -> if (save) "Lưu tin này" else "Bỏ lưu tin này"
}
