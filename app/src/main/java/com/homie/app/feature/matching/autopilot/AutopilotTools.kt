package com.homie.app.feature.matching.autopilot

/** Model used for planning by both planners; the assistant chat keeps `GeminiTextGenerator.GEMINI_MODEL`. */
const val AUTOPILOT_MODEL = "gemini-3.5-flash-lite"

/** One argument of a [ToolSpec]; [enumValues] makes it a string enum, [integer] an integer. */
data class ToolParam(
    val name: String,
    val description: String,
    val enumValues: List<String>? = null,
    val integer: Boolean = false,
    val required: Boolean = true
)

/** A function the model may call; declared once here and converted by each planner to its own wire format. */
data class ToolSpec(val name: String, val description: String, val params: List<ToolParam> = emptyList())

object AutopilotTools {
    const val EXPLORER_ACTION = "explorer_action"
    const val SCROLL = "scroll"
    const val GO_BACK = "go_back"
    const val ARG_ACTION = "action"
    const val ARG_COUNT = "count"
    const val ARG_DIRECTION = "direction"

    const val MAX_COUNT = 10

    val actionNames = mapOf(
        "like" to ExplorerKind.LIKE,
        "pass" to ExplorerKind.PASS,
        "super_like" to ExplorerKind.SUPER_LIKE,
        "undo" to ExplorerKind.UNDO,
        "open_profile" to ExplorerKind.OPEN_PROFILE
    )
    val directionNames = mapOf("up" to ScrollDirection.UP, "down" to ScrollDirection.DOWN)

    val all: List<ToolSpec> = listOf(
        ToolSpec(
            AutopilotCatalog.FUNCTION_NAVIGATE,
            AutopilotCatalog.NAVIGATE_DESCRIPTION,
            listOf(
                ToolParam(
                    AutopilotCatalog.ARG_SCREEN,
                    "Mã màn hình cần mở.",
                    enumValues = AutopilotCatalog.screens.map { it.id }
                )
            )
        ),
        ToolSpec(
            AutopilotCatalog.FUNCTION_ANSWER,
            AutopilotCatalog.ANSWER_DESCRIPTION,
            listOf(ToolParam(AutopilotCatalog.ARG_TEXT, "Câu trả lời ngắn bằng tiếng Việt."))
        ),
        ToolSpec(
            EXPLORER_ACTION,
            "Thao tác với người đang hiện trên màn Ghép đôi: thích, bỏ qua, siêu thích, hoàn tác hoặc xem hồ sơ.",
            listOf(
                ToolParam(ARG_ACTION, "Thao tác.", enumValues = actionNames.keys.toList()),
                ToolParam(ARG_COUNT, "Số lần lặp lại, từ 1 đến $MAX_COUNT. Mặc định 1.", integer = true, required = false)
            )
        ),
        ToolSpec(
            SCROLL,
            "Cuộn nội dung màn hình hiện tại lên hoặc xuống khoảng một màn.",
            listOf(ToolParam(ARG_DIRECTION, "Hướng cuộn.", enumValues = directionNames.keys.toList()))
        ),
        ToolSpec(GO_BACK, "Quay lại màn trước, giống nút Back của hệ thống.")
    )
}
