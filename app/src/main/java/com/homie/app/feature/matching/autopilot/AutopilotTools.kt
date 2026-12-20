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
    const val SELECT_TAB = "select_tab"
    const val SAVE_LISTING = "save_listing"
    const val CREATE_LISTING = "create_listing"
    const val EDIT_LISTING = "edit_listing"
    const val EDIT_PROFILE = "edit_profile"
    const val COLIVING_ACTION = "coliving_action"
    const val SQUAD_ACTION = "squad_action"
    const val ADMIN_ACTION = "admin_action"
    const val ARG_TAB = "tab"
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
                ),
                ToolParam(AutopilotCatalog.ARG_TARGET, "Đúng cụm từ người dùng gõ để chỉ màn hình đó.")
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
            SELECT_TAB,
            "Chuyển sang một tab trong màn hình có tab (Nhắn tin, Khám phá, Tin của tôi & đã lưu, Chia chi phí, Việc nhà, Phòng chung, Báo cáo & lịch sử).",
            listOf(ToolParam(ARG_TAB, "Tab cần chọn.", enumValues = TabCatalog.tabs.map { it.id }))
        ),
        ToolSpec(
            SAVE_LISTING,
            "Lưu hoặc bỏ lưu tin đăng đang mở trên màn chi tiết tin.",
            listOf(ToolParam(ARG_ACTION, "save = lưu, unsave = bỏ lưu.", enumValues = listOf("save", "unsave")))
        ),
        ToolSpec(
            CREATE_LISTING,
            "Đăng tin phòng mới từ mô tả của người dùng. App hiện thẻ xác nhận, chưa đăng gì cho đến khi người dùng bấm Gửi. Không chọn ảnh.",
            listOf(
                ToolParam(DraftMapper.ARG_DISTRICT, "Quận/khu vực, ví dụ Quận 3."),
                ToolParam(DraftMapper.ARG_PRICE, "Giá thuê mỗi tháng như người dùng nói (3 triệu, 3tr, 3000000)."),
                ToolParam(DraftMapper.ARG_AREA, "Diện tích m², số nguyên hoặc thập phân.", integer = true),
                ToolParam(DraftMapper.ARG_TITLE, "Tiêu đề nếu người dùng đặt.", required = false),
                ToolParam(DraftMapper.ARG_ROOM_TYPE, "Loại chỗ ở.", enumValues = ListingCatalog.roomTypes.map { it.first }, required = false),
                ToolParam(DraftMapper.ARG_AMENITIES, "Tiện ích, cách nhau bằng dấu phẩy, ví dụ Máy lạnh, Wifi.", required = false),
                ToolParam(DraftMapper.ARG_ADDRESS, "Địa chỉ cụ thể nếu có.", required = false),
                ToolParam(DraftMapper.ARG_DESCRIPTION, "Mô tả thêm nếu có.", required = false),
                ToolParam(DraftMapper.ARG_LISTING_TYPE, "has_room = có phòng tìm người (mặc định), seeking_room = đang tìm phòng.", enumValues = listOf("has_room", "seeking_room"), required = false),
                ToolParam(DraftMapper.ARG_DRAFT, "true khi người dùng muốn lưu nháp thay vì đăng.", enumValues = listOf("true", "false"), required = false)
            )
        ),
        ToolSpec(
            EDIT_LISTING,
            "Sửa tin đăng của chính người dùng: giá, tiêu đề hoặc trạng thái. App hiện thẻ xác nhận trước khi lưu.",
            listOf(
                ToolParam(DraftMapper.ARG_LISTING, "Tiêu đề (hoặc một phần) của tin cần sửa; bỏ trống nếu người dùng chỉ có một tin.", required = false),
                ToolParam(DraftMapper.ARG_PRICE, "Giá mới mỗi tháng như người dùng nói.", required = false),
                ToolParam(DraftMapper.ARG_NEW_TITLE, "Tiêu đề mới.", required = false),
                ToolParam(DraftMapper.ARG_STATUS, "Trạng thái mới: active = đang đăng, hidden = ẩn, matched = đã tìm được người, draft = nháp.", enumValues = listingStatusIds, required = false)
            )
        ),
        ToolSpec(
            EDIT_PROFILE,
            "Sửa hồ sơ của chính người dùng. Chỉ truyền các trường họ muốn đổi. App hiện thẻ xác nhận trước khi lưu.",
            listOf(
                ToolParam(DraftMapper.ARG_NAME, "Tên hiển thị mới.", required = false),
                ToolParam(DraftMapper.ARG_BIO, "Giới thiệu bản thân mới.", required = false),
                ToolParam(DraftMapper.ARG_SCHOOL, "Trường hoặc nơi làm việc.", required = false),
                ToolParam(DraftMapper.ARG_HOBBIES, "Sở thích, cách nhau bằng dấu phẩy.", required = false),
                ToolParam(DraftMapper.ARG_GENDER, "Giới tính.", enumValues = listOf("male", "female", "other"), required = false),
                ToolParam(DraftMapper.ARG_MIN_BUDGET, "Ngân sách thấp nhất mỗi tháng như người dùng nói.", required = false),
                ToolParam(DraftMapper.ARG_MAX_BUDGET, "Ngân sách cao nhất mỗi tháng như người dùng nói.", required = false),
                ToolParam(DraftMapper.ARG_DISTRICTS, "Quận ưa thích, cách nhau bằng dấu phẩy.", required = false)
            )
        ),
        ToolSpec(
            COLIVING_ACTION,
            "Việc trong phòng chung đang ở: thêm khoản chi, thanh toán nợ, thêm hoặc hoàn thành việc nhà, ghi chú, danh sách mua sắm, bình chọn, ký thỏa thuận. " +
                "App hiện thẻ xác nhận (trừ đánh dấu đã mua chạy ngay). Chỉ truyền điều người dùng nói, không tự điền số tiền hay thứ trong tuần.",
            listOf(
                ToolParam(ARG_KIND, "Loại việc.", enumValues = ColivingKind.entries.map { it.id }),
                ToolParam(ColivingMapper.ARG_TITLE, "Tên khoản chi hoặc việc nhà (tiền điện, đổ rác...).", required = false),
                ToolParam(ColivingMapper.ARG_AMOUNT, "Số tiền đúng như người dùng nói (600k, 1tr2, 600.000).", required = false),
                ToolParam(ColivingMapper.ARG_PAYER, "Người đã trả, để trống nếu là chính người dùng.", required = false),
                ToolParam(ColivingMapper.ARG_SPLIT_WITH, "Tên những người chia khoản chi, cách nhau bằng dấu phẩy; để trống nếu chia đều cả phòng.", required = false),
                ToolParam(ColivingMapper.ARG_PERSON, "Tên người liên quan (thanh toán nợ với ai, giao việc cho ai).", required = false),
                ToolParam(ColivingMapper.ARG_DAY, "Thứ trong tuần 1 = Thứ 2 .. 7 = Chủ nhật, chỉ khi người dùng nói.", integer = true, required = false),
                ToolParam(ColivingMapper.ARG_TEXT, "Nội dung ghi chú.", required = false),
                ToolParam(ColivingMapper.ARG_ITEM, "Tên món trong danh sách mua sắm.", required = false),
                ToolParam(ColivingMapper.ARG_QUANTITY, "Số lượng món (mặc định 1).", required = false),
                ToolParam(ColivingMapper.ARG_CHECKED, "true = đánh dấu đã mua, false = bỏ đánh dấu.", enumValues = listOf("true", "false"), required = false),
                ToolParam(ColivingMapper.ARG_POLL, "Câu hỏi (hoặc một phần) của cuộc bình chọn.", required = false),
                ToolParam(ColivingMapper.ARG_OPTION, "Phương án được chọn.", required = false)
            )
        ),
        ToolSpec(
            SQUAD_ACTION,
            "Việc với nhóm thuê chung: tạo nhóm, ghim một tin vào nhóm, bầu chọn tin đã ghim. App hiện thẻ xác nhận.",
            listOf(
                ToolParam(ARG_KIND, "Loại việc.", enumValues = SquadKind.entries.map { it.id }),
                ToolParam(SquadMapper.ARG_NAME, "Tên nhóm.", required = false),
                ToolParam(SquadMapper.ARG_MAX, "Số thành viên tối đa nếu người dùng nói.", integer = true, required = false),
                ToolParam(SquadMapper.ARG_MEMBERS, "Tên những người đã ghép đôi muốn mời, cách nhau bằng dấu phẩy.", required = false),
                ToolParam(SquadMapper.ARG_LISTING, "Tiêu đề (hoặc một phần) của tin.", required = false),
                ToolParam(SquadMapper.ARG_SQUAD, "Tên nhóm, để trống nếu người dùng chỉ có một nhóm.", required = false)
            )
        ),
        ToolSpec(
            ADMIN_ACTION,
            "Việc quản trị, chỉ cho tài khoản admin: ẩn hoặc hiện lại tin bị báo cáo, duyệt hoặc từ chối KYC, cấp hoặc thu hồi quyền admin, ẩn hồ sơ người dùng. " +
                "Không có xoá người dùng. App hiện thẻ xác nhận nêu rõ đối tượng.",
            listOf(
                ToolParam(ARG_KIND, "Loại việc.", enumValues = AdminKind.entries.map { it.id }),
                ToolParam(AdminMapper.ARG_TARGET, "Tiêu đề tin hoặc tên người đúng như người dùng gõ."),
                ToolParam(AdminMapper.ARG_REASON, "Lý do từ chối KYC, chỉ khi người dùng nói.", required = false)
            )
        ),
        ToolSpec(
            CANNOT_DO,
            "Người dùng nhờ LÀM một việc mà không hàm nào làm được (gọi điện, chọn ảnh, xác minh danh tính…). Dùng hàm này thay vì navigate; không bịa là đã làm.",
            listOf(ToolParam(ARG_WHAT, "Việc đó, ngắn gọn, bắt đầu bằng động từ tiếng Việt (ví dụ: đổi tên hiển thị)."))
        )
    )
}
