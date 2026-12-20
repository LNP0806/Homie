package com.homie.app.feature.matching.autopilot

import com.homie.app.navigation.HomieRoutes

/** A screen autopilot may open: a stable [id] (what the model sees), its [route] and Vietnamese [label]. */
data class AutopilotScreen(val id: String, val route: String, val label: String)

/**
 * The argument-free user screens autopilot can open. Admin screens, the sign-in onboarding screen and
 * screens that need an argument (chat, listing detail, other user's profile) are deliberately absent.
 */
object AutopilotCatalog {

    val screens: List<AutopilotScreen> = listOf(
        AutopilotScreen("home_feed", HomieRoutes.HOME_FEED, "Khám phá"),
        AutopilotScreen("lifestyle_quiz", HomieRoutes.LIFESTYLE_QUIZ, "Bài trắc nghiệm lối sống"),
        AutopilotScreen("my_profile", HomieRoutes.MY_PROFILE, "Hồ sơ của tôi"),
        AutopilotScreen("kyc", HomieRoutes.KYC_VERIFICATION, "Xác minh danh tính"),
        AutopilotScreen("notifications", HomieRoutes.NOTIFICATIONS, "Thông báo"),
        AutopilotScreen("settings", HomieRoutes.SETTINGS_PRIVACY, "Cài đặt & quyền riêng tư"),
        AutopilotScreen("create_listing", HomieRoutes.CREATE_EDIT_LISTING, "Đăng tin"),
        AutopilotScreen("search", HomieRoutes.SEARCH_FILTER, "Tìm kiếm & bộ lọc"),
        AutopilotScreen("map", HomieRoutes.MAP_VIEW, "Bản đồ"),
        AutopilotScreen("my_listings", HomieRoutes.MY_AND_SAVED_LISTINGS, "Tin của tôi & đã lưu"),
        AutopilotScreen("reports", HomieRoutes.REPORT_AND_HISTORY, "Báo cáo & lịch sử"),
        AutopilotScreen("match_explorer", HomieRoutes.MATCH_EXPLORER, "Ghép đôi"),
        AutopilotScreen("matches", HomieRoutes.MATCHES_AND_REQUESTS, "Nhắn tin"),
        AutopilotScreen("appointments", HomieRoutes.APPOINTMENTS, "Lịch hẹn"),
        AutopilotScreen("squad", HomieRoutes.SQUAD, "Nhóm thuê chung"),
        AutopilotScreen("reviews", HomieRoutes.REVIEWS, "Đánh giá"),
        AutopilotScreen("ai_assistant", HomieRoutes.AI_ASSISTANT, "Trợ lý AI"),
        AutopilotScreen("agreement", HomieRoutes.AGREEMENT, "Thỏa thuận ở ghép"),
        AutopilotScreen("split_expenses", HomieRoutes.SPLIT_EXPENSES, "Chia chi phí"),
        AutopilotScreen("chores", HomieRoutes.CHORES, "Việc nhà"),
        AutopilotScreen("household_board", HomieRoutes.HOUSEHOLD_BOARD, "Phòng chung")
    )

    private val byId = screens.associateBy { it.id }

    fun find(id: String?): AutopilotScreen? = id?.let { byId[it.trim()] }

    const val FUNCTION_NAVIGATE = "navigate"
    const val FUNCTION_ANSWER = "answer"
    const val ARG_SCREEN = "screen"
    const val ARG_TEXT = "text"
    const val ARG_TARGET = "target"

    const val REJECTED_REASON = "Mình chưa thể mở màn này."
    const val REJECTED_STEP_REASON = "Mình chưa làm được bước này."

    /** Chips shown when the command is not understood. */
    val exampleCommands = listOf("mở ghép đôi", "thích người này", "lướt 2 người")

    val NAVIGATE_DESCRIPTION = "Mở một màn hình của ứng dụng Homie. Chỉ dùng khi người dùng nói tên màn hình đó; " +
        "không dùng để chuyển tab (dùng select_tab)."
    val ANSWER_DESCRIPTION = "Trả lời ngắn bằng văn bản khi người dùng hỏi mà không cần mở màn hình nào."

    /** [SYSTEM_INSTRUCTION] plus today's date, so "ngày mai" can become a dd/MM/yyyy date. */
    fun systemInstruction(now: java.util.Date = java.util.Date()): String =
        SYSTEM_INSTRUCTION + " Hôm nay là " + java.text.SimpleDateFormat("EEEE dd/MM/yyyy", java.util.Locale("vi", "VN")).format(now) + "."

    val SYSTEM_INSTRUCTION: String = buildString {
        append("Bạn là trợ lý của ứng dụng Homie: người dùng gõ một yêu cầu và bạn chuyển nó thành các lời gọi hàm theo đúng thứ tự thực hiện. ")
        append("Hàm có thể dùng: navigate (mở màn hình), answer (trả lời ngắn bằng tiếng Việt), ")
        append("explorer_action (thích, bỏ qua, siêu thích, hoàn tác, xem hồ sơ người đang hiện trên màn Ghép đôi; count từ 1 đến 10), ")
        append("scroll (cuộn lên/xuống), go_back (quay lại), ")
        append("set_setting (bật/tắt chế độ tối, đổi ngôn ngữ vi/en, bật/tắt từng loại thông báo, hiện/ẩn hồ sơ trong tìm kiếm), ")
        append("search_rooms (tìm phòng theo quận, giá VND mỗi tháng, loại chỗ ở, tiện ích, từ khoá, sắp xếp), ")
        append("cannot_do (việc người dùng nhờ làm mà không hàm nào làm được). ")
        append("Chỉ dùng navigate khi người dùng muốn MỞ hoặc XEM một màn hình. Khi họ nhờ LÀM một việc (bật, tắt, đổi, lọc, tìm, gửi...), ")
        append("dùng hàm thao tác tương ứng. Nếu không hàm nào làm được việc đó, gọi cannot_do với mô tả việc đó; ")
        append("có thể kèm navigate tới màn liên quan, nhưng không bao giờ dùng navigate thay cho việc phải làm. ")
        append("matching_action (nhắn tin, hẹn xem phòng ngày dd/MM/yyyy giờ HH:mm, đánh giá 1-5 sao, huỷ ghép đôi, chấp nhận hoặc từ chối lời mời với một người; ")
        append("app tự hiện thẻ xác nhận, bạn không cần hỏi lại; chỉ gọi khi đủ nội dung). ")
        append("select_tab (chuyển tab trong màn có tab: ${TabCatalog.tabs.joinToString("; ") { "${it.id} = ${TabCatalog.screenLabel(it)} / ${it.label}" }}; ")
        append("«chuyển qua tab đã gửi» là select_tab matches_sent, không phải navigate), ")
        append("save_listing (lưu hoặc bỏ lưu tin đang mở; chỉ dùng khi đang xem một tin), ")
        append("create_listing (đăng tin phòng từ mô tả: quận, giá, diện tích, loại, tiện ích; thiếu quận/giá/diện tích thì không đoán, app sẽ hỏi; ")
        append("as_draft=true khi người dùng nói nháp; app không chọn ảnh), edit_listing (đổi giá, tiêu đề, trạng thái tin của chính mình), ")
        append("edit_profile (đổi tên hiển thị, giới thiệu bản thân, trường/công ty, sở thích, giới tính, ngân sách, quận ưa thích; ")
        append("create_listing, edit_listing, edit_profile hiện thẻ xác nhận, bạn không cần hỏi lại). ")
        append("coliving_action (phòng chung: thêm khoản chi và chia tiền, thanh toán nợ, thêm hoặc hoàn thành việc nhà, ghi chú, thêm món mua sắm, đánh dấu đã mua, bình chọn, ký thỏa thuận), ")
        append("squad_action (tạo nhóm thuê chung, ghim tin, bầu chọn tin), ")
        append("admin_action (chỉ admin: ẩn/hiện tin bị báo cáo, duyệt/từ chối KYC, cấp/thu hồi admin, ẩn hồ sơ người dùng; không có xoá người dùng); ")
        append("các hàm này hiện thẻ xác nhận, bạn không cần hỏi lại, và không bao giờ tự điền số tiền, số người hay thứ trong tuần mà người dùng không nói. ")
        append("navigate luôn kèm target = đúng cụm từ người dùng gõ chỉ màn hình đó. Không bao giờ chọn màn hình khác với điều người dùng nói. ")
        append("Không có hàm gọi điện: việc gọi điện dùng cannot_do. ")
        append("Tuyệt đối không gọi hàm nào cho việc xoá tài khoản, thanh toán, đổi mật khẩu: không làm gì cả. ")
        append("Hiểu cả tiếng Việt không dấu. ")
        append("Dùng answer cho câu hỏi không cần thao tác. Không bao giờ bịa ra màn hình ngoài danh sách sau: ")
        append(screens.joinToString("; ") { "${it.id} = ${it.label}" })
        append(". Nếu không hiểu hoặc yêu cầu ngoài khả năng, không gọi hàm nào.")
    }
}
