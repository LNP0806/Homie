package com.homie.app.feature.coliving.ui

import androidx.compose.runtime.Composable
import com.homie.app.core.ui.components.FeaturePlaceholderScreen
import com.homie.app.core.ui.components.ScreenQuickAction
import com.homie.app.navigation.HomieRoutes

private const val OWNER = "Module 4 • Co-living (24120463 - Nguyễn Hồ Quang Tiến)"

@Composable
fun HouseholdBoardScreen(onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Bảng tin phòng (Household)",
        moduleOwner = OWNER,
        description = "Không gian sống chung: nội quy ghim, thông báo phòng, danh sách mua sắm chung, bình chọn nhanh & quản lý thành viên.",
        firestoreCrudInfo = "households, notes, shopping_items (CRUD)",
        quickActions = listOf(
            ScreenQuickAction("Thoả thuận điện tử") { onNavigate(HomieRoutes.AGREEMENT) },
            ScreenQuickAction("Chi tiêu chung") { onNavigate(HomieRoutes.SPLIT_EXPENSES) },
            ScreenQuickAction("Lịch việc nhà") { onNavigate(HomieRoutes.CHORES) },
            ScreenQuickAction("Admin Dashboard") { onNavigate(HomieRoutes.ADMIN_DASHBOARD) }
        )
    )
}

@Composable
fun AgreementScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Thoả thuận ở ghép điện tử",
        moduleOwner = OWNER,
        description = "Chọn mẫu thoả thuận, điền điều khoản (tiền phòng, cọc, điện nước, giờ yên tĩnh, khách, thú cưng), ký điện tử & xuất PDF.",
        firestoreCrudInfo = "agreements (Create / Read / Update)",
        onNavigateBack = onBack
    )
}

@Composable
fun SplitExpensesScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Chi tiêu chung (Split Expenses)",
        moduleOwner = OWNER,
        description = "Ghi khoản chi kèm ảnh hoá đơn, chia đều / theo tỉ lệ / tuỳ chỉnh, tự tính ai nợ ai, biểu đồ chi tiêu & nhắc hạn đóng tiền.",
        firestoreCrudInfo = "expenses, settlements (CRUD)",
        onNavigateBack = onBack
    )
}

@Composable
fun ChoresScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Lịch việc nhà (Chores)",
        moduleOwner = OWNER,
        description = "Tạo việc nhà lặp theo tuần, phân công luân phiên tự động, nhắc việc, check-in hoàn thành có ảnh & bảng xếp hạng tháng.",
        firestoreCrudInfo = "chores, chore_logs (CRUD)",
        onNavigateBack = onBack
    )
}
