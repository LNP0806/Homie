package com.homie.app.feature.matching.ui

import androidx.compose.runtime.Composable
import com.homie.app.core.ui.components.FeaturePlaceholderScreen
import com.homie.app.core.ui.components.ScreenQuickAction
import com.homie.app.navigation.HomieRoutes

private const val OWNER = "Module 3 • Matching & Communication (23120322 - Lê Thanh Phong)"

@Composable
fun MatchExplorerScreen(onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Match Explorer",
        moduleOwner = OWNER,
        description = "Vuốt thẻ người ở ghép tiềm năng: ảnh, điểm tương thích, 3 điểm chung nổi bật. Phải = thích, Trái = bỏ qua, Lên = siêu thích.",
        firestoreCrudInfo = "swipes, matches (Create); users (Read)",
        quickActions = listOf(
            ScreenQuickAction("Danh sách Match & Yêu cầu") { onNavigate(HomieRoutes.MATCHES_AND_REQUESTS) },
            ScreenQuickAction("Xem hồ sơ & % Hợp") { onNavigate(HomieRoutes.userCompatibility()) },
            ScreenQuickAction("Nhóm ở ghép (Squad)") { onNavigate(HomieRoutes.SQUAD) },
            ScreenQuickAction("Trợ lý AI Homie") { onNavigate(HomieRoutes.AI_ASSISTANT) }
        )
    )
}

@Composable
fun MatchesAndRequestsScreen(onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Ghép đôi & Trò chuyện",
        moduleOwner = OWNER,
        description = "Tab Đã ghép / Yêu cầu nhận / Yêu cầu gửi; chấp nhận, từ chối, thu hồi, huỷ ghép & mở phòng chat.",
        firestoreCrudInfo = "match_requests, matches (Read / Update / Delete)",
        quickActions = listOf(
            ScreenQuickAction("Mở Chat 1-1 mẫu") { onNavigate(HomieRoutes.chat()) },
            ScreenQuickAction("Lịch hẹn xem phòng") { onNavigate(HomieRoutes.APPOINTMENTS) },
            ScreenQuickAction("Nhóm ở ghép (Squad)") { onNavigate(HomieRoutes.SQUAD) },
            ScreenQuickAction("Đánh giá & Nhận xét") { onNavigate(HomieRoutes.REVIEWS) },
            ScreenQuickAction("Trợ lý AI Homie") { onNavigate(HomieRoutes.AI_ASSISTANT) }
        )
    )
}

@Composable
fun ChatScreen(
    conversationId: String,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    FeaturePlaceholderScreen(
        title = "Chat 1-1 ($conversationId)",
        moduleOwner = OWNER,
        description = "Nhắn tin realtime (Firestore snapshot), gửi ảnh, vị trí, chia sẻ tin đăng, trạng thái đang nhập/đã xem & câu mở đầu từ AI.",
        firestoreCrudInfo = "conversations, messages (Create / Read / Update / Delete)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction("Tạo lịch hẹn xem phòng") { onNavigate(HomieRoutes.APPOINTMENTS) }
        )
    )
}

@Composable
fun AppointmentsScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Lịch hẹn xem phòng",
        moduleOwner = OWNER,
        description = "Tạo & xác nhận lịch hẹn xem phòng, lịch calendar + danh sách, nhắc trước 1 giờ qua FCM, check-in & ghi kết quả.",
        firestoreCrudInfo = "appointments (Create / Read / Update / Delete)",
        onNavigateBack = onBack
    )
}

@Composable
fun SquadScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Nhóm ở ghép (Squad)",
        moduleOwner = OWNER,
        description = "Lập nhóm 2–4 người cùng tìm phòng, chat nhóm, ghim tin ứng viên, bỏ phiếu chọn phòng & chuyển thành Household khi chốt.",
        firestoreCrudInfo = "squads, squad_votes, messages (CRUD)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction("Chuyển sang Không gian phòng") { onNavigate(HomieRoutes.HOUSEHOLD_BOARD) }
        )
    )
}

@Composable
fun ReviewsScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Đánh giá & Nhận xét",
        moduleOwner = OWNER,
        description = "Đánh giá bạn ở ghép / chủ phòng theo 5 tiêu chí, viết nhận xét kèm ảnh, phản hồi đánh giá & cập nhật Trust Score.",
        firestoreCrudInfo = "reviews (Create / Read / Update / Delete)",
        onNavigateBack = onBack
    )
}

@Composable
fun AiAssistantScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Trợ lý AI Homie (Gemini)",
        moduleOwner = OWNER,
        description = "Chatbot Gemini tư vấn khu vực/giá, kiểm tra dấu hiệu lừa đảo, tóm tắt hồ sơ, soạn tin nhắn làm quen & giải thích thoả thuận.",
        firestoreCrudInfo = "ai_chats (Create / Read / Delete)",
        onNavigateBack = onBack
    )
}
