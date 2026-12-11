package com.homie.app.feature.listings.ui

import androidx.compose.runtime.Composable
import com.homie.app.core.ui.components.FeaturePlaceholderScreen
import com.homie.app.core.ui.components.ScreenQuickAction
import com.homie.app.navigation.HomieRoutes

private const val OWNER = "Module 2 • Listings & Discovery (23120321 - Lâm Nhật Phong)"

@Composable
fun HomeFeedScreen(onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Homie – Khám phá",
        moduleOwner = OWNER,
        description = "Feed tin đăng xếp hạng theo điểm tương thích & khoảng cách. 2 tab: 'Có phòng – tìm người' và 'Tìm phòng – tìm bạn'.",
        firestoreCrudInfo = "listings (Read), saved_listings (Create)",
        quickActions = listOf(
            ScreenQuickAction("Đăng tin mới") { onNavigate(HomieRoutes.CREATE_EDIT_LISTING) },
            ScreenQuickAction("Chi tiết tin mẫu") { onNavigate(HomieRoutes.listingDetail()) },
            ScreenQuickAction("Tìm kiếm & Lọc") { onNavigate(HomieRoutes.SEARCH_FILTER) },
            ScreenQuickAction("Bản đồ tin đăng") { onNavigate(HomieRoutes.MAP_VIEW) },
            ScreenQuickAction("Tin của tôi & Đã lưu") { onNavigate(HomieRoutes.MY_AND_SAVED_LISTINGS) },
            ScreenQuickAction("Báo cáo & Lịch sử xem") { onNavigate(HomieRoutes.REPORT_AND_HISTORY) },
            ScreenQuickAction("Trợ lý AI Homie") { onNavigate(HomieRoutes.AI_ASSISTANT) }
        )
    )
}

@Composable
fun CreateEditListingScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Tạo / Chỉnh sửa tin đăng",
        moduleOwner = OWNER,
        description = "Wizard 4 bước: loại tin → thông tin phòng (giá, diện tích, tiện ích, ảnh tối đa 10, vị trí) → tiêu chí bạn ở ghép → xem trước & đăng.",
        firestoreCrudInfo = "listings (Create / Update)",
        onNavigateBack = onBack
    )
}

@Composable
fun ListingDetailScreen(
    listingId: String,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    FeaturePlaceholderScreen(
        title = "Chi tiết tin đăng ($listingId)",
        moduleOwner = OWNER,
        description = "Gallery ảnh, thông tin phòng, bản đồ, khoảng cách tới trường/công ty, chi phí/người, thẻ chủ tin & điểm tương thích.",
        firestoreCrudInfo = "listings, users (Read); views (Update)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction("Nhắn tin chủ phòng") { onNavigate(HomieRoutes.chat()) },
            ScreenQuickAction("Hẹn xem phòng") { onNavigate(HomieRoutes.APPOINTMENTS) },
            ScreenQuickAction("Báo cáo tin") { onNavigate(HomieRoutes.REPORT_AND_HISTORY) }
        )
    )
}

@Composable
fun SearchFilterScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Tìm kiếm & Bộ lọc nâng cao",
        moduleOwner = OWNER,
        description = "Từ khoá, khoảng giá, bán kính quanh địa điểm, loại phòng, tiện ích, giới tính, điểm tương thích tối thiểu & lưu bộ lọc.",
        firestoreCrudInfo = "listings (Read); saved_filters (Create / Delete)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction("Xem trên bản đồ") { onNavigate(HomieRoutes.MAP_VIEW) }
        )
    )
}

@Composable
fun MapViewScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Bản đồ tin đăng",
        moduleOwner = OWNER,
        description = "Google Maps với marker giá, clustering, bottom sheet xem nhanh, vòng bán kính quanh trường/công ty & heatmap giá thuê.",
        firestoreCrudInfo = "listings (Geo Query Read)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction("Mở chi tiết tin mẫu") { onNavigate(HomieRoutes.listingDetail()) }
        )
    )
}

@Composable
fun MyAndSavedListingsScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    FeaturePlaceholderScreen(
        title = "Tin của tôi & Tin đã lưu",
        moduleOwner = OWNER,
        description = "Quản lý tin (Đang hiển thị / Nháp / Đã ẩn / Đã tìm được), thống kê lượt xem/lưu & danh sách tin đã lưu kèm ghi chú riêng.",
        firestoreCrudInfo = "listings, saved_listings (Read / Update / Delete)",
        onNavigateBack = onBack,
        quickActions = listOf(
            ScreenQuickAction("Tạo tin mới") { onNavigate(HomieRoutes.CREATE_EDIT_LISTING) }
        )
    )
}

@Composable
fun ReportAndHistoryScreen(onBack: () -> Unit) {
    FeaturePlaceholderScreen(
        title = "Báo cáo & Lịch sử xem",
        moduleOwner = OWNER,
        description = "Báo cáo tin giả/lừa đảo kèm ảnh chứng cứ, theo dõi xử lý, cảnh báo AI nghi ngờ lừa đảo & lịch sử tin đã xem gần đây.",
        firestoreCrudInfo = "reports (Create / Read); view_history (CRUD)",
        onNavigateBack = onBack
    )
}
