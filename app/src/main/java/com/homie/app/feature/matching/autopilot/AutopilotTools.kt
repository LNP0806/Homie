package com.homie.app.feature.matching.autopilot

import com.homie.app.feature.listings.model.ListingCatalog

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
    const val SET_SETTING = "set_setting"
    const val SEARCH_ROOMS = "search_rooms"
    const val CANNOT_DO = "cannot_do"
    const val MATCHING_ACTION = "matching_action"
    const val ARG_KIND = "kind"
    const val ARG_PERSON = "person"
    const val ARG_TEXT_BODY = "text"
    const val ARG_DATE = "date"
    const val ARG_TIME = "time"
    const val ARG_LOCATION = "location"
    const val ARG_RATING = "rating"
    const val ARG_SETTING = "setting"
    const val ARG_VALUE = "value"
    const val ARG_WHAT = "what"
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
        ToolSpec(GO_BACK, "Quay lại màn trước, giống nút Back của hệ thống."),
        ToolSpec(
            SET_SETTING,
            "Bật/tắt hoặc đổi một cài đặt ngay trên màn Cài đặt & quyền riêng tư.",
            listOf(
                ToolParam(ARG_SETTING, "Cài đặt cần đổi.", enumValues = SettingKey.entries.map { it.id }),
                ToolParam(ARG_VALUE, "on = bật, off = tắt; với language dùng vi hoặc en.", enumValues = listOf("on", "off", "vi", "en"))
            )
        ),
        ToolSpec(
            SEARCH_ROOMS,
            "Tìm phòng: điền bộ lọc trên màn Tìm kiếm & bộ lọc và hiện kết quả. Chỉ truyền các tiêu chí người dùng nói.",
            listOf(
                ToolParam(SearchFilterMapper.ARG_DISTRICT, "Quận/khu vực, ví dụ Quận 5, Bình Thạnh; nhiều nơi thì cách nhau bằng dấu phẩy.", required = false),
                ToolParam(SearchFilterMapper.ARG_MIN_PRICE, "Giá thấp nhất, VND mỗi tháng (4 triệu = 4000000).", integer = true, required = false),
                ToolParam(SearchFilterMapper.ARG_MAX_PRICE, "Giá cao nhất, VND mỗi tháng (dưới 4 triệu = 4000000).", integer = true, required = false),
                ToolParam(
                    SearchFilterMapper.ARG_ROOM_TYPE,
                    "Loại chỗ ở.",
                    enumValues = ListingCatalog.roomTypes.map { it.first },
                    required = false
                ),
                ToolParam(SearchFilterMapper.ARG_AMENITY, "Tiện ích cần có, ví dụ Máy lạnh, Wifi.", required = false),
                ToolParam(SearchFilterMapper.ARG_KEYWORD, "Từ khoá tự do.", required = false),
                ToolParam(SearchFilterMapper.ARG_SORT, "Cách sắp xếp.", enumValues = SearchFilterMapper.sortNames, required = false)
            )
        ),
        ToolSpec(
            MATCHING_ACTION,
            "Việc ghi dữ liệu với một người đã ghép đôi: nhắn tin, hẹn xem phòng, viết đánh giá, huỷ ghép đôi, chấp nhận hoặc từ chối lời mời. " +
                "App sẽ hiện thẻ xác nhận, chưa gửi gì cho đến khi người dùng bấm Gửi.",
            listOf(
                ToolParam(ARG_KIND, "Loại việc.", enumValues = HeavyKind.entries.map { it.id }),
                ToolParam(ARG_PERSON, "Tên người đó đúng như người dùng gõ."),
                ToolParam(ARG_TEXT_BODY, "Nội dung tin nhắn, lời đánh giá hoặc ghi chú hẹn.", required = false),
                ToolParam(ARG_DATE, "Ngày hẹn dạng dd/MM/yyyy.", required = false),
                ToolParam(ARG_TIME, "Giờ hẹn dạng HH:mm (24 giờ).", required = false),
                ToolParam(ARG_LOCATION, "Địa điểm hẹn.", required = false),
                ToolParam(ARG_RATING, "Số sao từ 1 đến 5 cho đánh giá.", integer = true, required = false)
            )
        ),
        ToolSpec(
            CANNOT_DO,
            "Người dùng nhờ LÀM một việc mà không hàm nào làm được. Dùng hàm này thay vì navigate; không bịa là đã làm.",
            listOf(ToolParam(ARG_WHAT, "Việc đó, ngắn gọn, bắt đầu bằng động từ tiếng Việt (ví dụ: đổi tên hiển thị)."))
        )
    )
}
