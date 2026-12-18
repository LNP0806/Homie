package com.homie.app.feature.identity.ui

import androidx.compose.runtime.Composable
import com.homie.app.core.ui.components.FeaturePlaceholderScreen
import com.homie.app.core.ui.components.ScreenQuickAction
import com.homie.app.navigation.HomieRoutes

private const val OWNER = "Module 1 • Identity & Trust (23120292 - Nguyễn Quốc Lộc)"

@Composable
fun OnboardingAuthScreen(onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Onboarding & Đăng nhập",
        moduleOwner = OWNER,
        description = "3 trang giới thiệu, đăng ký/đăng nhập Email, Google, SĐT (OTP), quên mật khẩu & xác thực email.",
        firestoreCrudInfo = "users (Create / Read)",
        quickActions = listOf(
            ScreenQuickAction("Làm Lifestyle Quiz") { onNavigate(HomieRoutes.LIFESTYLE_QUIZ) },
            ScreenQuickAction("Vào Trang chủ") { onNavigate(HomieRoutes.HOME_FEED) }
        )
    )
}

@Composable
fun LifestyleQuizScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Bộ câu hỏi lối sống",
        moduleOwner = OWNER,
        description = "Wizard nhiều bước (giờ ngủ, sạch sẽ, hút thuốc, thú cưng, nấu ăn, khách, ngân sách, khu vực) kèm trọng số ưu tiên.",
        firestoreCrudInfo = "lifestyle_profiles (Create / Update)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction("Xem điểm tương thích mẫu") { onNavigate(HomieRoutes.userCompatibility()) }
        )
    )
}

@Composable
fun MyProfileScreen(onNavigate: (String) -> Unit, onSignOut: (() -> Unit)? = null) {
    FeaturePlaceholderScreen(
        title = "Hồ sơ cá nhân",
        moduleOwner = OWNER,
        description = "Quản lý ảnh đại diện, bộ ảnh (tối đa 6), bio, trường/công ty, sở thích, huy hiệu xác minh & xem trước hồ sơ.",
        firestoreCrudInfo = "users (Read / Update / Delete ảnh Storage)",
        quickActions = listOf(
            ScreenQuickAction("Onboarding / Đăng nhập") { onNavigate(HomieRoutes.ONBOARDING_AUTH) },
            ScreenQuickAction("Lifestyle Quiz") { onNavigate(HomieRoutes.LIFESTYLE_QUIZ) },
            ScreenQuickAction("Xác minh KYC") { onNavigate(HomieRoutes.KYC_VERIFICATION) },
            ScreenQuickAction("Hồ sơ người khác & % Hợp") { onNavigate(HomieRoutes.userCompatibility()) },
            ScreenQuickAction("Thông báo") { onNavigate(HomieRoutes.NOTIFICATIONS) },
            ScreenQuickAction("Cài đặt & Riêng tư") { onNavigate(HomieRoutes.SETTINGS_PRIVACY) },
            ScreenQuickAction("Admin Dashboard") { onNavigate(HomieRoutes.ADMIN_DASHBOARD) }
        ) + listOfNotNull(onSignOut?.let { ScreenQuickAction("Đăng xuất", it) })
    )
}

@Composable
fun KycVerificationScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Xác minh danh tính (KYC)",
        moduleOwner = OWNER,
        description = "Xác minh email sinh viên, chụp CCCD 2 mặt (ML Kit OCR đọc số CCCD & họ tên), chụp selfie đối chiếu & theo dõi trạng thái.",
        firestoreCrudInfo = "verifications (Create / Read)",
        onNavigateBack = onBack
    )
}

@Composable
fun UserProfileCompatibilityScreen(
    userId: String,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    FeaturePlaceholderScreen(
        title = "Hồ sơ & Điểm tương thích ($userId)",
        moduleOwner = OWNER,
        description = "Xem hồ sơ công khai, điểm tương thích (%), biểu đồ radar so sánh tiêu chí & giải thích từ Gemini AI.",
        firestoreCrudInfo = "users, lifestyle_profiles, match_requests (Read / Create)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction("Nhắn tin") { onNavigate(HomieRoutes.chat()) },
            ScreenQuickAction("Đánh giá") { onNavigate(HomieRoutes.REVIEWS) }
        )
    )
}

@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Trung tâm thông báo",
        moduleOwner = OWNER,
        description = "Danh sách thông báo theo nhóm (ghép đôi, tin nhắn, lịch hẹn, hệ thống), đánh dấu đã đọc, xoá, deep-link & FCM.",
        firestoreCrudInfo = "notifications (Read / Update / Delete)",
        onNavigateBack = onBack
    )
}

@Composable
fun SettingsPrivacyScreen(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    FeaturePlaceholderScreen(
        title = "Cài đặt & Quyền riêng tư",
        moduleOwner = OWNER,
        description = "Ẩn/hiện hồ sơ, danh sách chặn, tuỳ chỉnh thông báo, ngôn ngữ, Dark mode, đổi mật khẩu & xoá tài khoản.",
        firestoreCrudInfo = "users.settings, blocks (Read / Update / Delete)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction(if (isDarkMode) "Chuyển Light Mode" else "Chuyển Dark Mode") {
                onToggleDarkMode(!isDarkMode)
            }
        )
    )
}
