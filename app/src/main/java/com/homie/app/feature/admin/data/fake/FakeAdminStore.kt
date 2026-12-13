package com.homie.app.feature.admin.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.AppNotification
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.ListingType
import com.homie.app.core.model.Report
import com.homie.app.core.model.User
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.admin.data.AdminAgreementTemplate
import com.homie.app.feature.admin.data.AdminCategory
import com.homie.app.feature.admin.data.CategoryType
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared in-memory store for all 3 fake Admin repositories so actions in Moderation & Management
 * immediately reflect on AdminDashboardScreen.
 */
@Singleton
class FakeAdminStore @Inject constructor() {

    private val dayMs = 86_400_000L
    private val now = System.currentTimeMillis()
    val seq = AtomicInteger(200)

    data class State(
        val users: List<User>,
        val listings: List<Listing>,
        val verifications: List<VerificationRequest>,
        val reports: List<Report>,
        val notifications: List<AppNotification>,
        val categories: List<AdminCategory>,
        val templates: List<AdminAgreementTemplate>,
        val matchTimestamps: List<Long>
    )

    val state = MutableStateFlow(
        State(
            users = FakeDataset.users.mapIndexed { idx, u ->
                val status = when (idx) {
                    0, 1, 4 -> VerificationStatus.VERIFIED
                    2, 3 -> VerificationStatus.PENDING
                    else -> VerificationStatus.UNVERIFIED
                }
                u.copy(
                    role = if (u.uid == DEMO_USER_ID) UserRole.ADMIN else UserRole.USER,
                    verificationStatus = status,
                    badges = if (status == VerificationStatus.VERIFIED) listOf("Đã xác minh") else emptyList(),
                    createdAt = now - (idx * 2L) * dayMs
                )
            },
            listings = listOf(
                Listing(
                    id = "lst_1",
                    ownerId = "demo_linh",
                    type = ListingType.HAS_ROOM,
                    title = "Tìm nữ ở ghép chung cư mini Nguyễn Văn Cừ",
                    pricePerMonthVnd = 2_600_000L,
                    areaSqm = 28.0,
                    district = "Quận 5",
                    address = "227 Nguyễn Văn Cừ, Q.5",
                    status = ListingStatus.ACTIVE,
                    viewCount = 128,
                    createdAt = now - 1L * dayMs
                ),
                Listing(
                    id = "lst_2",
                    ownerId = "demo_minh",
                    type = ListingType.HAS_ROOM,
                    title = "Phòng máy lạnh gần ĐH Bách Khoa, giờ tự do",
                    pricePerMonthVnd = 2_200_000L,
                    areaSqm = 24.0,
                    district = "Quận 10",
                    address = "268 Lý Thường Kiệt, Q.10",
                    status = ListingStatus.ACTIVE,
                    viewCount = 94,
                    createdAt = now - 2L * dayMs
                ),
                Listing(
                    id = "lst_3",
                    ownerId = "demo_duc",
                    type = ListingType.HAS_ROOM,
                    title = "Căn hộ cao cấp Quận 1 giá cực rẻ 900k/tháng",
                    pricePerMonthVnd = 900_000L,
                    areaSqm = 45.0,
                    district = "Quận 1",
                    address = "Nguyễn Huệ, Q.1",
                    status = ListingStatus.ACTIVE,
                    viewCount = 310,
                    aiScamFlagged = true,
                    aiScamReason = "Giá thuê thấp bất thường so với mặt bằng Quận 1 (>75%)",
                    createdAt = now - 3L * dayMs
                ),
                Listing(
                    id = "lst_4",
                    ownerId = "demo_trang",
                    type = ListingType.SEEKING_ROOM,
                    title = "Sinh viên UEH tìm bạn nữ ghép phòng Q.3/Q.5",
                    pricePerMonthVnd = 2_500_000L,
                    district = "Quận 5",
                    address = "Khu vực Quận 5",
                    status = ListingStatus.ACTIVE,
                    viewCount = 64,
                    createdAt = now - 5L * dayMs
                ),
                Listing(
                    id = "lst_5",
                    ownerId = "demo_huy",
                    type = ListingType.HAS_ROOM,
                    title = "Phòng studio Thủ Đức gần Khu Công Nghệ Cao",
                    pricePerMonthVnd = 2_400_000L,
                    areaSqm = 30.0,
                    district = "Thủ Đức",
                    address = "Lê Văn Việt, TP. Thủ Đức",
                    status = ListingStatus.MATCHED,
                    viewCount = 152,
                    createdAt = now - 10L * dayMs
                )
            ),
            verifications = listOf(
                VerificationRequest(
                    id = "kyc_1",
                    userId = "demo_minh",
                    studentEmail = "22120321@hcmut.edu.vn",
                    idCardNumber = "079202014589",
                    extractedFullName = "NGUYỄN QUANG MINH",
                    frontIdImageUrl = "demo://cccd_front_minh",
                    backIdImageUrl = "demo://cccd_back_minh",
                    selfieImageUrl = "demo://selfie_minh",
                    status = VerificationStatus.PENDING,
                    createdAt = now - 4L * 3_600_000L
                ),
                VerificationRequest(
                    id = "kyc_2",
                    userId = "demo_trang",
                    studentEmail = "trang.nguyen@st.ueh.edu.vn",
                    idCardNumber = "079304088211",
                    extractedFullName = "TRẦN THU TRANG",
                    frontIdImageUrl = "demo://cccd_front_trang",
                    backIdImageUrl = "demo://cccd_back_trang",
                    selfieImageUrl = "demo://selfie_trang",
                    status = VerificationStatus.PENDING,
                    createdAt = now - 12L * 3_600_000L
                )
            ),
            reports = listOf(
                Report(
                    id = "rep_1",
                    reporterId = "demo_linh",
                    targetType = "listing",
                    targetId = "lst_3",
                    reason = "Nghi ngờ lừa đảo tiền cọc",
                    description = "Giá căn hộ Quận 1 chỉ 900k và yêu cầu chuyển khoản giữ chỗ trước khi xem phòng.",
                    evidenceUrls = listOf("demo://evidence_chat_1"),
                    status = "open",
                    createdAt = now - 2L * 3_600_000L
                ),
                Report(
                    id = "rep_2",
                    reporterId = "demo_huy",
                    targetType = "user",
                    targetId = "demo_an",
                    reason = "Tin nhắn quấy rối",
                    description = "Liên tục gửi tin nhắn quảng cáo môi giới bất động sản.",
                    status = "open",
                    createdAt = now - 15L * 3_600_000L
                )
            ),
            notifications = emptyList(),
            categories = listOf(
                AdminCategory("cat_1", CategoryType.AMENITY, "Máy lạnh"),
                AdminCategory("cat_2", CategoryType.AMENITY, "Máy giặt riêng"),
                AdminCategory("cat_3", CategoryType.AMENITY, "Chỗ để xe miễn phí"),
                AdminCategory("cat_4", CategoryType.DISTRICT, "Quận 5"),
                AdminCategory("cat_5", CategoryType.DISTRICT, "Quận 10"),
                AdminCategory("cat_6", CategoryType.DISTRICT, "Thủ Đức"),
                AdminCategory("cat_7", CategoryType.LIFESTYLE_QUESTION, "Giờ ngủ & thức dậy"),
                AdminCategory("cat_8", CategoryType.LIFESTYLE_QUESTION, "Mức độ sạch sẽ chung")
            ),
            templates = listOf(
                AdminAgreementTemplate(
                    id = "tpl_student",
                    name = "Mẫu sinh viên tiêu chuẩn",
                    description = "Phù hợp nhóm 2-4 sinh viên thuê trọ / chung cư mini.",
                    defaultUtilitySplitRule = "Chia đều theo đầu người cuối tháng",
                    defaultQuietHours = "22:30 - 06:30",
                    defaultOvernightGuestPolicy = "Báo trước tối thiểu 24 giờ",
                    defaultPetPolicy = "Không nuôi thú cưng"
                ),
                AdminAgreementTemplate(
                    id = "tpl_young_pro",
                    name = "Mẫu người đi làm linh hoạt",
                    description = "Giờ giấc thoải mái, chia điện nước linh hoạt.",
                    defaultUtilitySplitRule = "Điện chia theo thực tế, nước & wifi chia đều",
                    defaultQuietHours = "23:30 - 07:00",
                    defaultOvernightGuestPolicy = "Báo trước trong nhóm chat phòng",
                    defaultPetPolicy = "Cho phép thú cưng nhỏ nếu giữ vệ sinh"
                )
            ),
            matchTimestamps = listOf(
                now - 3_600_000L,
                now - 6L * 3_600_000L,
                now - 2L * dayMs,
                now - 3L * dayMs,
                now - 4L * dayMs,
                now - 12L * dayMs,
                now - 20L * dayMs
            )
        )
    )
}
