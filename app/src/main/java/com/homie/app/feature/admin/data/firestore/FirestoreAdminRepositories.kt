package com.homie.app.feature.admin.data.firestore

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AppNotification
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.Match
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await

class FirestoreAdminAnalyticsRepository(
    private val db: FirebaseFirestore
) : AdminAnalyticsRepository {

    override fun observeMetrics(range: TimeRangeFilter): Flow<DashboardMetrics> {
        val usersFlow = db.collection(FirestoreCollections.USERS).asFlow<User>()
        val listingsFlow = db.collection(FirestoreCollections.LISTINGS).asFlow<Listing>()
        val matchesFlow = db.collection(FirestoreCollections.MATCHES).asFlow<Match>()
        val reportsFlow = db.collection(FirestoreCollections.REPORTS).asFlow<Report>()
        val verificationsFlow = db.collection(FirestoreCollections.VERIFICATIONS).asFlow<VerificationRequest>()

        return combine(usersFlow, listingsFlow, matchesFlow, reportsFlow, verificationsFlow) { users, listings, matches, reports, verifications ->
            val cutoff = System.currentTimeMillis() - range.days * 86_400_000L
            val newUsers = users.count { it.createdAt >= cutoff }
            val newListings = listings.count { it.createdAt >= cutoff }
            val totalMatches = matches.count { it.createdAt >= cutoff }
            val openReports = reports.count { it.status == "open" || it.status == "reviewing" }
            val pendingKyc = verifications.count { it.status == VerificationStatus.PENDING }
            val verifiedUsers = users.count { it.verificationStatus == VerificationStatus.VERIFIED }

            val topDistricts = listings
                .filter { it.district.isNotBlank() }
                .groupingBy { it.district }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(5)
                .map { DistrictListingCount(it.key, it.value) }

            val trend = listOf(
                TrendPoint("Users", newUsers),
                TrendPoint("Tin", newListings),
                TrendPoint("Match", totalMatches),
                TrendPoint("Báo cáo", openReports)
            )

            DashboardMetrics(
                range = range,
                newUsers = newUsers,
                newListings = newListings,
                totalMatches = totalMatches,
                openReports = openReports,
                pendingKyc = pendingKyc,
                verifiedUsers = verifiedUsers,
                totalUsers = users.size,
                activityTrend = trend,
                topDistricts = topDistricts
            )
        }
    }
}

class FirestoreAdminModerationRepository(
    private val db: FirebaseFirestore
) : AdminModerationRepository {

    override fun observeVerifications(): Flow<List<VerificationRequest>> =
        db.collection(FirestoreCollections.VERIFICATIONS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .asFlow()

    override fun observeReports(): Flow<List<Report>> =
        db.collection(FirestoreCollections.REPORTS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .asFlow()

    override suspend fun approveVerification(verificationId: String, adminId: String): AppResult<Unit> =
        firestoreCall {
            val verRef = db.collection(FirestoreCollections.VERIFICATIONS).document(verificationId)
            val req = verRef.get().await().toObject(VerificationRequest::class.java)
                ?: throw IllegalStateException("Không tìm thấy yêu cầu xác minh")
            val userRef = db.collection(FirestoreCollections.USERS).document(req.userId)
            val notifRef = db.collection(FirestoreCollections.NOTIFICATIONS).document()

            db.runBatch { batch ->
                batch.update(
                    verRef,
                    mapOf(
                        "status" to VerificationStatus.VERIFIED,
                        "rejectionReason" to "",
                        "reviewedByAdminId" to adminId
                    )
                )
                batch.update(
                    userRef,
                    mapOf(
                        "verificationStatus" to VerificationStatus.VERIFIED,
                        "badges" to FieldValue.arrayUnion("Đã xác minh")
                    )
                )
                batch.set(
                    notifRef,
                    AppNotification(
                        id = notifRef.id,
                        userId = req.userId,
                        category = "system",
                        title = "Xác minh danh tính thành công",
                        body = "Hồ sơ của bạn đã được gắn huy hiệu Đã xác minh."
                    )
                )
            }.await()
            Unit
        }

    override suspend fun rejectVerification(
        verificationId: String,
        adminId: String,
        reason: String
    ): AppResult<Unit> {
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) return AppResult.Error("Vui lòng nhập lý do từ chối")
        return firestoreCall {
            val verRef = db.collection(FirestoreCollections.VERIFICATIONS).document(verificationId)
            val req = verRef.get().await().toObject(VerificationRequest::class.java)
                ?: throw IllegalStateException("Không tìm thấy yêu cầu xác minh")
            val userRef = db.collection(FirestoreCollections.USERS).document(req.userId)
            val notifRef = db.collection(FirestoreCollections.NOTIFICATIONS).document()

            db.runBatch { batch ->
                batch.update(
                    verRef,
                    mapOf(
                        "status" to VerificationStatus.REJECTED,
                        "rejectionReason" to cleanReason,
                        "reviewedByAdminId" to adminId
                    )
                )
                batch.update(userRef, "verificationStatus", VerificationStatus.REJECTED)
                batch.set(
                    notifRef,
                    AppNotification(
                        id = notifRef.id,
                        userId = req.userId,
                        category = "system",
                        title = "Yêu cầu xác minh bị từ chối",
                        body = "Lý do: $cleanReason"
                    )
                )
            }.await()
            Unit
        }
    }

    override suspend fun resolveReport(
        reportId: String,
        action: ModerationAction,
        note: String,
        adminId: String
    ): AppResult<Unit> =
        firestoreCall {
            val repRef = db.collection(FirestoreCollections.REPORTS).document(reportId)
            val report = repRef.get().await().toObject(Report::class.java)
                ?: throw IllegalStateException("Không tìm thấy báo cáo")
            if (action == ModerationAction.HIDE_LISTING && report.targetType != "listing") {
                throw IllegalArgumentException("Chỉ áp dụng ẩn tin đăng cho báo cáo tin đăng")
            }
            val newStatus = if (action == ModerationAction.DISMISS) "dismissed" else "resolved"
            val cleanNote = note.trim()
            val logEntry = buildString {
                append("[${action.label}] bởi $adminId")
                if (cleanNote.isNotEmpty()) append(": $cleanNote")
            }

            val listingRef = if (report.targetType == "listing" && report.targetId.isNotBlank()) {
                db.collection(FirestoreCollections.LISTINGS).document(report.targetId)
            } else null
            val listingSnap = if (listingRef != null && (action == ModerationAction.HIDE_LISTING || action == ModerationAction.WARN_USER)) {
                listingRef.get().await()
            } else null

            val userRef = if (report.targetType == "user" && report.targetId.isNotBlank()) {
                db.collection(FirestoreCollections.USERS).document(report.targetId)
            } else null
            val userExists = if (userRef != null && (action == ModerationAction.SUSPEND_USER || action == ModerationAction.BAN_USER)) {
                userRef.get().await().exists()
            } else false

            val warnedUserId = if (action == ModerationAction.WARN_USER) {
                when (report.targetType) {
                    "user" -> report.targetId
                    "listing" -> listingSnap?.getString("ownerId").orEmpty()
                    else -> ""
                }
            } else ""

            db.runBatch { batch ->
                batch.update(repRef, mapOf("status" to newStatus, "adminActionLog" to logEntry))
                if (action == ModerationAction.HIDE_LISTING && listingRef != null && listingSnap?.exists() == true) {
                    batch.update(listingRef, "status", ListingStatus.HIDDEN)
                }
                if ((action == ModerationAction.SUSPEND_USER || action == ModerationAction.BAN_USER) &&
                    userRef != null && userExists
                ) {
                    batch.update(userRef, "isProfileVisible", false)
                }
                if (warnedUserId.isNotBlank()) {
                    val warnRef = db.collection(FirestoreCollections.NOTIFICATIONS).document()
                    batch.set(
                        warnRef,
                        AppNotification(
                            id = warnRef.id,
                            userId = warnedUserId,
                            category = "system",
                            title = "Cảnh cáo vi phạm từ quản trị viên",
                            body = cleanNote.ifEmpty { "Nội dung hoặc tài khoản của bạn nhận cảnh cáo liên quan đến: ${report.reason}" }
                        )
                    )
                }
                if (report.reporterId.isNotBlank()) {
                    val notifRef = db.collection(FirestoreCollections.NOTIFICATIONS).document()
                    batch.set(
                        notifRef,
                        AppNotification(
                            id = notifRef.id,
                            userId = report.reporterId,
                            category = "system",
                            title = "Báo cáo vi phạm đã được xử lý",
                            body = "Kết quả: ${action.label}"
                        )
                    )
                }
            }.await()
            Unit
        }
}

class FirestoreAdminManagementRepository(
    private val db: FirebaseFirestore
) : AdminManagementRepository {

    override fun observeUsers(): Flow<List<User>> =
        db.collection(FirestoreCollections.USERS).asFlow()

    override fun observeListings(): Flow<List<Listing>> =
        db.collection(FirestoreCollections.LISTINGS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .asFlow()

    override fun observeCategories(): Flow<List<AdminCategory>> =
        db.collection(FirestoreCollections.CATEGORIES).asFlow()

    override fun observeTemplates(): Flow<List<AdminAgreementTemplate>> =
        db.collection(FirestoreCollections.TEMPLATES).asFlow()

    override suspend fun toggleUserRole(uid: String): AppResult<Unit> =
        firestoreCall {
            val doc = db.collection(FirestoreCollections.USERS).document(uid)
            db.runTransaction { tx ->
                val current = tx.get(doc).getString("role") ?: UserRole.USER
                val next = if (current == UserRole.ADMIN) UserRole.USER else UserRole.ADMIN
                tx.update(doc, "role", next)
            }.await()
            Unit
        }

    override suspend fun toggleUserVisibility(uid: String): AppResult<Unit> =
        firestoreCall {
            val doc = db.collection(FirestoreCollections.USERS).document(uid)
            db.runTransaction { tx ->
                val current = tx.get(doc).getBoolean("isProfileVisible") ?: true
                tx.update(doc, "isProfileVisible", !current)
            }.await()
            Unit
        }

    override suspend fun deleteUser(uid: String): AppResult<Unit> =
        firestoreCall {
            db.collection(FirestoreCollections.USERS).document(uid).delete().await()
            Unit
        }

    override suspend fun updateListingStatus(listingId: String, newStatus: String): AppResult<Unit> =
        firestoreCall {
            db.collection(FirestoreCollections.LISTINGS).document(listingId).update("status", newStatus).await()
            Unit
        }

    override suspend fun deleteListing(listingId: String): AppResult<Unit> =
        firestoreCall {
            db.collection(FirestoreCollections.LISTINGS).document(listingId).delete().await()
            Unit
        }

    override suspend fun addCategory(type: String, name: String): AppResult<AdminCategory> {
        val clean = name.trim()
        if (clean.isEmpty()) return AppResult.Error("Tên danh mục không được để trống")
        return firestoreCall {
            val doc = db.collection(FirestoreCollections.CATEGORIES).document()
            val created = AdminCategory(id = doc.id, type = type, name = clean, isActive = true)
            doc.set(created).await()
            created
        }
    }

    override suspend fun toggleCategoryActive(categoryId: String): AppResult<Unit> =
        firestoreCall {
            val doc = db.collection(FirestoreCollections.CATEGORIES).document(categoryId)
            db.runTransaction { tx ->
                val active = tx.get(doc).getBoolean("isActive") ?: true
                tx.update(doc, "isActive", !active)
            }.await()
            Unit
        }

    override suspend fun deleteCategory(categoryId: String): AppResult<Unit> =
        firestoreCall {
            db.collection(FirestoreCollections.CATEGORIES).document(categoryId).delete().await()
            Unit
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
        return firestoreCall {
            val doc = db.collection(FirestoreCollections.TEMPLATES).document()
            val created = AdminAgreementTemplate(
                id = doc.id,
                name = cleanName,
                description = description.trim(),
                defaultUtilitySplitRule = utilityRule.trim().ifEmpty { "Chia đều theo đầu người" },
                defaultQuietHours = quietHours.trim().ifEmpty { "22:30 - 06:30" },
                defaultOvernightGuestPolicy = guestPolicy.trim().ifEmpty { "Báo trước 24 giờ" },
                defaultPetPolicy = petPolicy.trim().ifEmpty { "Không nuôi thú cưng" }
            )
            doc.set(created).await()
            created
        }
    }

    override suspend fun deleteTemplate(templateId: String): AppResult<Unit> =
        firestoreCall {
            db.collection(FirestoreCollections.TEMPLATES).document(templateId).delete().await()
            Unit
        }
}
