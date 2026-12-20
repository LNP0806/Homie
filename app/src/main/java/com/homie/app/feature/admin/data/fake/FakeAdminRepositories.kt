package com.homie.app.feature.admin.data.fake

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AppNotification
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.Report
import com.homie.app.core.model.User
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.admin.data.AdminAgreementTemplate
import com.homie.app.feature.admin.data.AdminAnalyticsRepository
import com.homie.app.feature.admin.data.AdminCategory
import com.homie.app.feature.admin.data.AdminManagementRepository
import com.homie.app.feature.admin.data.AdminModerationRepository
import com.homie.app.feature.admin.data.DashboardMetrics
import com.homie.app.feature.admin.data.DistrictListingCount
import com.homie.app.feature.admin.data.ModerationAction
import com.homie.app.feature.admin.data.TimeRangeFilter
import com.homie.app.feature.admin.data.TrendPoint
import com.homie.app.feature.identity.data.fake.FakeIdentityStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeAdminAnalyticsRepository @Inject constructor(
    private val store: FakeAdminStore,
    private val identityStore: FakeIdentityStore
) : AdminAnalyticsRepository {

    override fun observeMetrics(range: TimeRangeFilter): Flow<DashboardMetrics> =
        combine(store.state, identityStore.verifications) { admin, submitted ->
            admin.copy(verifications = mergeVerifications(admin.verifications, submitted))
        }.map { s ->
            val now = System.currentTimeMillis()
            val cutoff = now - range.days * 86_400_000L

            val newUsers = s.users.count { it.createdAt >= cutoff }
            val newListings = s.listings.count { it.createdAt >= cutoff }
            val matches = s.matchTimestamps.count { it >= cutoff }
            val openReports = s.reports.count { it.status == "open" || it.status == "reviewing" }
            val pendingKyc = s.verifications.count { it.status == VerificationStatus.PENDING }
            val verifiedUsers = s.users.count { it.verificationStatus == VerificationStatus.VERIFIED }

            val topDistricts = s.listings
                .filter { it.district.isNotBlank() }
                .groupingBy { it.district }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(5)
                .map { DistrictListingCount(it.key, it.value) }

            val trend = when (range) {
                TimeRangeFilter.DAY -> listOf(
                    TrendPoint("0-6h", 1),
                    TrendPoint("6-12h", (newUsers + newListings).coerceAtLeast(2)),
                    TrendPoint("12-18h", (matches + 1).coerceAtLeast(1)),
                    TrendPoint("18-24h", 2)
                )
                TimeRangeFilter.WEEK -> listOf(
                    TrendPoint("T2", 3),
                    TrendPoint("T3", 5),
                    TrendPoint("T4", 4),
                    TrendPoint("T5", 6),
                    TrendPoint("T6", (newListings + 2).coerceAtLeast(3)),
                    TrendPoint("T7", (matches + 2).coerceAtLeast(2)),
                    TrendPoint("CN", (newUsers + 1).coerceAtLeast(2))
                )
                TimeRangeFilter.MONTH -> listOf(
                    TrendPoint("Tuần 1", 9),
                    TrendPoint("Tuần 2", 14),
                    TrendPoint("Tuần 3", 12),
                    TrendPoint("Tuần 4", (newUsers + newListings + matches).coerceAtLeast(6))
                )
            }

            DashboardMetrics(
                range = range,
                newUsers = newUsers,
                newListings = newListings,
                totalMatches = matches,
                openReports = openReports,
                pendingKyc = pendingKyc,
                verifiedUsers = verifiedUsers,
                totalUsers = s.users.size,
                activityTrend = trend,
                topDistricts = topDistricts
            )
        }
}

/** KYC requests submitted through Identity, shown beside the admin seed ones (admin copy wins on equal id). */
private fun mergeVerifications(
    adminOwned: List<VerificationRequest>,
    submitted: List<VerificationRequest>
): List<VerificationRequest> = adminOwned + submitted.filter { s -> adminOwned.none { it.id == s.id } }

@Singleton
class FakeAdminModerationRepository @Inject constructor(
    private val store: FakeAdminStore,
    private val identityStore: FakeIdentityStore
) : AdminModerationRepository {

    override fun observeVerifications(): Flow<List<VerificationRequest>> =
        combine(store.state, identityStore.verifications) { s, submitted ->
            mergeVerifications(s.verifications, submitted).sortedWith(
                compareBy<VerificationRequest> { it.status != VerificationStatus.PENDING }
                    .thenByDescending { it.createdAt }
            )
        }

    override fun observeReports(): Flow<List<Report>> =
        store.state.map { s ->
            s.reports.sortedWith(
                compareBy<Report> { it.status != "open" && it.status != "reviewing" }
                    .thenByDescending { it.createdAt }
            )
        }

    override suspend fun approveVerification(verificationId: String, adminId: String): AppResult<Unit> =
        review(
            verificationId, adminId, VerificationStatus.VERIFIED, "",
            "Xác minh danh tính thành công", "Hồ sơ của bạn đã được gắn huy hiệu Đã xác minh."
        )

    override suspend fun rejectVerification(
        verificationId: String,
        adminId: String,
        reason: String
    ): AppResult<Unit> {
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) return AppResult.Error("Vui lòng nhập lý do từ chối")
        return review(
            verificationId, adminId, VerificationStatus.REJECTED, cleanReason,
            "Yêu cầu xác minh bị từ chối", "Lý do: $cleanReason"
        )
    }

    /** Applies the decision to the admin store and, for requests submitted through Identity, to the identity store. */
    private fun review(
        verificationId: String,
        adminId: String,
        status: String,
        reason: String,
        notifTitle: String,
        notifBody: String
    ): AppResult<Unit> {
        val target = mergeVerifications(store.state.value.verifications, identityStore.verifications.value)
            .firstOrNull { it.id == verificationId }
            ?: return AppResult.Error("Không tìm thấy yêu cầu xác minh")
        val approved = status == VerificationStatus.VERIFIED

        fun User.reviewed() = copy(
            verificationStatus = status,
            badges = if (approved) (badges + "Đã xác minh").distinct() else badges
        )

        fun VerificationRequest.reviewed() =
            if (id == verificationId) copy(status = status, rejectionReason = reason, reviewedByAdminId = adminId) else this

        val notif = AppNotification(
            id = "notif_${store.seq.incrementAndGet()}",
            userId = target.userId,
            category = "system",
            title = notifTitle,
            body = notifBody
        )
        store.state.update { s ->
            s.copy(
                verifications = s.verifications.map { it.reviewed() },
                users = s.users.map { if (it.uid == target.userId) it.reviewed() else it },
                notifications = listOf(notif) + s.notifications
            )
        }
        identityStore.verifications.update { list -> list.map { it.reviewed() } }
        if (identityStore.verifications.value.any { it.id == verificationId }) {
            identityStore.users.update { list -> list.map { if (it.uid == target.userId) it.reviewed() else it } }
            identityStore.notifications.update { listOf(notif) + it }
        }
        return AppResult.Success(Unit)
    }

    override suspend fun resolveReport(
        reportId: String,
        action: ModerationAction,
        note: String,
        adminId: String
    ): AppResult<Unit> {
        val report = store.state.value.reports.firstOrNull { it.id == reportId }
            ?: return AppResult.Error("Không tìm thấy báo cáo")
        if (action == ModerationAction.HIDE_LISTING && report.targetType != "listing") {
            return AppResult.Error("Chỉ áp dụng ẩn tin đăng cho báo cáo tin đăng")
        }

        val newStatus = if (action == ModerationAction.DISMISS) "dismissed" else "resolved"
        val cleanNote = note.trim()
        val logEntry = buildString {
            append("[${action.label}] bởi $adminId")
            if (cleanNote.isNotEmpty()) append(": $cleanNote")
        }

        var warningNotif: AppNotification? = null
        store.state.update { s ->
            val updatedReports = s.reports.map { r ->
                if (r.id == reportId) r.copy(status = newStatus, adminActionLog = logEntry) else r
            }
            val updatedListings = if (action == ModerationAction.HIDE_LISTING && report.targetType == "listing") {
                s.listings.map { l -> if (l.id == report.targetId) l.copy(status = ListingStatus.HIDDEN) else l }
            } else {
                s.listings
            }
            val updatedUsers = if (
                (action == ModerationAction.SUSPEND_USER || action == ModerationAction.BAN_USER) &&
                report.targetType == "user"
            ) {
                s.users.map { u -> if (u.uid == report.targetId) u.copy(isProfileVisible = false) else u }
            } else {
                s.users
            }
            val newNotifs = mutableListOf<AppNotification>()
            if (action == ModerationAction.WARN_USER) {
                val targetUserId = when (report.targetType) {
                    "user" -> report.targetId
                    "listing" -> s.listings.firstOrNull { it.id == report.targetId }?.ownerId.orEmpty()
                    else -> ""
                }
                if (targetUserId.isNotBlank()) {
                    val warn = AppNotification(
                        id = "notif_${store.seq.incrementAndGet()}",
                        userId = targetUserId,
                        category = "system",
                        title = "Cảnh cáo vi phạm từ quản trị viên",
                        body = cleanNote.ifEmpty { "Nội dung hoặc tài khoản của bạn nhận cảnh cáo liên quan đến: ${report.reason}" }
                    )
                    warningNotif = warn
                    newNotifs += warn
                }
            }
            if (report.reporterId.isNotBlank()) {
                newNotifs += AppNotification(
                    id = "notif_${store.seq.incrementAndGet()}",
                    userId = report.reporterId,
                    category = "system",
                    title = "Báo cáo vi phạm đã được xử lý",
                    body = "Kết quả: ${action.label}"
                )
            }
            s.copy(
                reports = updatedReports,
                listings = updatedListings,
                users = updatedUsers,
                notifications = newNotifs + s.notifications
            )
        }
        warningNotif?.let { warn ->
            if (identityStore.users.value.any { it.uid == warn.userId }) {
                identityStore.notifications.update { listOf(warn) + it }
            }
        }
        return AppResult.Success(Unit)
    }
}

@Singleton
class FakeAdminManagementRepository @Inject constructor(
    private val store: FakeAdminStore
) : AdminManagementRepository {

    override fun observeUsers(): Flow<List<User>> = store.state.map { it.users }

    override fun observeListings(): Flow<List<Listing>> = store.state.map { it.listings }

    override fun observeCategories(): Flow<List<AdminCategory>> = store.state.map { it.categories }

    override fun observeTemplates(): Flow<List<AdminAgreementTemplate>> = store.state.map { it.templates }

    override suspend fun toggleUserRole(uid: String): AppResult<Unit> {
        store.state.update { s ->
            s.copy(
                users = s.users.map { u ->
                    if (u.uid == uid) {
                        u.copy(role = if (u.role == UserRole.ADMIN) UserRole.USER else UserRole.ADMIN)
                    } else {
                        u
                    }
                }
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun toggleUserVisibility(uid: String): AppResult<Unit> {
        store.state.update { s ->
            s.copy(
                users = s.users.map { u ->
                    if (u.uid == uid) u.copy(isProfileVisible = !u.isProfileVisible) else u
                }
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteUser(uid: String): AppResult<Unit> {
        store.state.update { s -> s.copy(users = s.users.filterNot { it.uid == uid }) }
        return AppResult.Success(Unit)
    }

    override suspend fun updateListingStatus(listingId: String, newStatus: String): AppResult<Unit> {
        store.state.update { s ->
            s.copy(
                listings = s.listings.map { l ->
                    if (l.id == listingId) l.copy(status = newStatus) else l
                }
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteListing(listingId: String): AppResult<Unit> {
        store.state.update { s -> s.copy(listings = s.listings.filterNot { it.id == listingId }) }
        return AppResult.Success(Unit)
    }

    override suspend fun addCategory(type: String, name: String): AppResult<AdminCategory> {
        val clean = name.trim()
        if (clean.isEmpty()) return AppResult.Error("Tên danh mục không được để trống")
        val created = AdminCategory(
            id = "cat_${store.seq.incrementAndGet()}",
            type = type,
            name = clean,
            isActive = true
        )
        store.state.update { s -> s.copy(categories = listOf(created) + s.categories) }
        return AppResult.Success(created)
    }

    override suspend fun toggleCategoryActive(categoryId: String): AppResult<Unit> {
        store.state.update { s ->
            s.copy(
                categories = s.categories.map { c ->
                    if (c.id == categoryId) c.copy(isActive = !c.isActive) else c
                }
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteCategory(categoryId: String): AppResult<Unit> {
        store.state.update { s -> s.copy(categories = s.categories.filterNot { it.id == categoryId }) }
        return AppResult.Success(Unit)
    }

    override suspend fun addTemplate(
        name: String,
        description: String,
        utilityRule: String,
        quietHours: String,
        guestPolicy: String,
        petPolicy: String
    ): AppResult<AdminAgreementTemplate> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return AppResult.Error("Tên mẫu thoả thuận không được để trống")
        val created = AdminAgreementTemplate(
            id = "tpl_${store.seq.incrementAndGet()}",
            name = cleanName,
            description = description.trim(),
            defaultUtilitySplitRule = utilityRule.trim().ifEmpty { "Chia đều theo đầu người" },
            defaultQuietHours = quietHours.trim().ifEmpty { "22:30 - 06:30" },
            defaultOvernightGuestPolicy = guestPolicy.trim().ifEmpty { "Báo trước 24 giờ" },
            defaultPetPolicy = petPolicy.trim().ifEmpty { "Không nuôi thú cưng" }
        )
        store.state.update { s -> s.copy(templates = listOf(created) + s.templates) }
        return AppResult.Success(created)
    }

    override suspend fun deleteTemplate(templateId: String): AppResult<Unit> {
        store.state.update { s -> s.copy(templates = s.templates.filterNot { it.id == templateId }) }
        return AppResult.Success(Unit)
    }
}
