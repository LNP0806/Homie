package com.homie.app.feature.admin.ui

import androidx.compose.runtime.Composable
import com.homie.app.core.ui.components.FeaturePlaceholderScreen
import com.homie.app.core.ui.components.ScreenQuickAction
import com.homie.app.navigation.HomieRoutes

private const val OWNER = "Module 4 • Admin (24120463 - Nguyễn Hồ Quang Tiến)"

@Composable
fun AdminDashboardScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Admin – Dashboard thống kê",
        moduleOwner = OWNER,
        description = "Tổng quan người dùng mới, tin đăng mới, số match, báo cáo theo ngày/tuần/tháng, tỉ lệ xác minh & khu vực nổi bật.",
        firestoreCrudInfo = "users, listings, matches, reports (Read / Aggregate)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction("Duyệt KYC & Báo cáo") { onNavigate(HomieRoutes.ADMIN_MODERATION) },
            ScreenQuickAction("Quản lý User & Tin") { onNavigate(HomieRoutes.ADMIN_MANAGEMENT) }
        )
    )
}

@Composable
fun AdminModerationScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Admin – Duyệt KYC & Báo cáo",
        moduleOwner = OWNER,
        description = "Hàng đợi KYC (đối chiếu CCCD/selfie, duyệt/từ chối) & hàng đợi báo cáo (ẩn tin, cảnh cáo, khoá tài khoản, ghi log).",
        firestoreCrudInfo = "verifications, reports, users (Read / Update)",
        onNavigateBack = onBack
    )
}

@Composable
fun AdminManagementScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Admin – Quản lý User & Tin đăng",
        moduleOwner = OWNER,
        description = "Tìm kiếm, lọc, chỉnh sửa, ẩn/hiện, xoá người dùng & tin đăng; cấu hình danh mục tiện ích, khu vực, mẫu thoả thuận & câu hỏi.",
        firestoreCrudInfo = "users, listings, categories, templates (CRUD)",
        onNavigateBack = onBack
    )
}
