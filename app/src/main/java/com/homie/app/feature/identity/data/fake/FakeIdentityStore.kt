package com.homie.app.feature.identity.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.AppNotification
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.User
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.identity.data.BlockedUser
import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeIdentityStore @Inject constructor() {

    val users = MutableStateFlow(
        FakeDataset.users.map { user ->
            if (user.uid == DEMO_USER_ID) {
                user.copy(
                    avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
                    photoUrls = listOf(
                        "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=600",
                        "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=600"
                    ),
                    verificationStatus = VerificationStatus.UNVERIFIED,
                    role = UserRole.ADMIN,
                    trustScore = 4.9,
                    badges = listOf("Email đã xác thực")
                )
            } else {
                user.copy(
                    verificationStatus = VerificationStatus.VERIFIED,
                    trustScore = 4.8,
                    badges = listOf("Đã xác minh CCCD", "Sinh viên")
                )
            }
        }
    )

    val lifestyleProfiles = MutableStateFlow(FakeDataset.lifestyleProfiles)

    val verifications = MutableStateFlow<List<VerificationRequest>>(emptyList())

    val notifications = MutableStateFlow(
        listOf(
            AppNotification(
                id = "notif_1",
                userId = DEMO_USER_ID,
                category = "match",
                title = "Bạn có kết nối mới với Ngọc Linh",
                body = "Độ tương thích lối sống đạt 94%. Hãy gửi lời chào ngay!",
                deepLinkRoute = HomieRoutes.MATCHES_AND_REQUESTS,
                isRead = false,
                createdAt = System.currentTimeMillis() - 15 * 60_000L
            ),
            AppNotification(
                id = "notif_2",
                userId = DEMO_USER_ID,
                category = "chat",
                title = "Tin nhắn mới từ Gia Huy",
                body = "Cuối tuần này bạn rảnh qua xem phòng không?",
                deepLinkRoute = HomieRoutes.chatWith("demo_huy"),
                isRead = false,
                createdAt = System.currentTimeMillis() - 45 * 60_000L
            ),
            AppNotification(
                id = "notif_3",
                userId = DEMO_USER_ID,
                category = "appointment",
                title = "Nhắc lịch xem phòng ngày mai",
                body = "14:00 tại 227 Nguyễn Văn Cừ, Quận 5.",
                deepLinkRoute = HomieRoutes.APPOINTMENTS,
                isRead = true,
                createdAt = System.currentTimeMillis() - 3 * 3600_000L
            ),
            AppNotification(
                id = "notif_4",
                userId = DEMO_USER_ID,
                category = "household",
                title = "Khoản chi tiền điện tháng này",
                body = "Gia Huy vừa thêm hóa đơn tiền điện 680.000đ cần chia.",
                deepLinkRoute = HomieRoutes.SPLIT_EXPENSES,
                isRead = false,
                createdAt = System.currentTimeMillis() - 6 * 3600_000L
            ),
            AppNotification(
                id = "notif_5",
                userId = DEMO_USER_ID,
                category = "system",
                title = "Hoàn tất xác minh KYC để tăng uy tín",
                body = "Tài khoản đã xác minh CCCD nhận được nhiều lượt match hơn 2.5x.",
                deepLinkRoute = HomieRoutes.KYC_VERIFICATION,
                isRead = true,
                createdAt = System.currentTimeMillis() - 24 * 3600_000L
            )
        )
    )

    val blockedUsers = MutableStateFlow(
        listOf(
            BlockedUser(
                id = "block_1",
                blockerId = DEMO_USER_ID,
                blockedUserId = "demo_duc",
                blockedDisplayName = "Anh Đức",
                reason = "Không phù hợp thói quen hút thuốc"
            )
        )
    )

    fun upsertUser(user: User) {
        users.update { list ->
            if (list.any { it.uid == user.uid }) {
                list.map { if (it.uid == user.uid) user else it }
            } else {
                list + user
            }
        }
    }

    fun upsertLifestyleProfile(profile: LifestyleProfile) {
        lifestyleProfiles.update { list ->
            if (list.any { it.uid == profile.uid }) {
                list.map { if (it.uid == profile.uid) profile else it }
            } else {
                list + profile
            }
        }
    }

    fun addVerification(request: VerificationRequest): VerificationRequest {
        val saved = request.copy(
            id = request.id.ifBlank { "kyc_${UUID.randomUUID().toString().take(8)}" },
            status = VerificationStatus.PENDING,
            createdAt = System.currentTimeMillis()
        )
        verifications.update { list -> list.filterNot { it.userId == saved.userId } + saved }
        users.update { list ->
            list.map {
                if (it.uid == saved.userId) {
                    it.copy(verificationStatus = VerificationStatus.PENDING, updatedAt = System.currentTimeMillis())
                } else {
                    it
                }
            }
        }
        return saved
    }
}
