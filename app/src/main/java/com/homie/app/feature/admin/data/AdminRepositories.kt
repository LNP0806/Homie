package com.homie.app.feature.admin.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import com.homie.app.core.model.Report
import com.homie.app.core.model.User
import com.homie.app.core.model.VerificationRequest
import kotlinx.coroutines.flow.Flow

interface AdminAnalyticsRepository {
    fun observeMetrics(range: TimeRangeFilter): Flow<DashboardMetrics>
}

interface AdminModerationRepository {
    fun observeVerifications(): Flow<List<VerificationRequest>>
    fun observeReports(): Flow<List<Report>>

    suspend fun approveVerification(verificationId: String, adminId: String): AppResult<Unit>
    suspend fun rejectVerification(verificationId: String, adminId: String, reason: String): AppResult<Unit>

    suspend fun resolveReport(
        reportId: String,
        action: ModerationAction,
        note: String,
        adminId: String
    ): AppResult<Unit>
}

interface AdminManagementRepository {
    fun observeUsers(): Flow<List<User>>
    fun observeListings(): Flow<List<Listing>>
    fun observeCategories(): Flow<List<AdminCategory>>
    fun observeTemplates(): Flow<List<AdminAgreementTemplate>>

    suspend fun toggleUserRole(uid: String): AppResult<Unit>
    suspend fun toggleUserVisibility(uid: String): AppResult<Unit>
    suspend fun deleteUser(uid: String): AppResult<Unit>

    suspend fun updateListingStatus(listingId: String, newStatus: String): AppResult<Unit>
    suspend fun deleteListing(listingId: String): AppResult<Unit>

    suspend fun addCategory(type: String, name: String): AppResult<AdminCategory>
    suspend fun toggleCategoryActive(categoryId: String): AppResult<Unit>
    suspend fun deleteCategory(categoryId: String): AppResult<Unit>

    suspend fun addTemplate(
        name: String,
        description: String,
        utilityRule: String,
        quietHours: String,
        guestPolicy: String,
        petPolicy: String
    ): AppResult<AdminAgreementTemplate>

    suspend fun deleteTemplate(templateId: String): AppResult<Unit>
}
