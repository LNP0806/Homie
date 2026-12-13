package com.homie.app.feature.admin.data.fake

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.admin.data.CategoryType
import com.homie.app.feature.admin.data.ModerationAction
import com.homie.app.feature.admin.data.TimeRangeFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeAdminRepositoriesTest {

    @Test
    fun approveKyc_updatesVerificationUserAndDashboardMetrics() = runBlocking {
        val store = FakeAdminStore()
        val analytics = FakeAdminAnalyticsRepository(store)
        val moderation = FakeAdminModerationRepository(store)
        val management = FakeAdminManagementRepository(store)

        val beforeMetrics = analytics.observeMetrics(TimeRangeFilter.MONTH).first()
        val pending = moderation.observeVerifications().first().first { it.status == VerificationStatus.PENDING }

        val res = moderation.approveVerification(pending.id, "demo_me")
        assertTrue(res is AppResult.Success)

        val afterMetrics = analytics.observeMetrics(TimeRangeFilter.MONTH).first()
        assertEquals(beforeMetrics.verifiedUsers + 1, afterMetrics.verifiedUsers)
        assertEquals(beforeMetrics.pendingKyc - 1, afterMetrics.pendingKyc)

        val user = management.observeUsers().first().first { it.uid == pending.userId }
        assertEquals(VerificationStatus.VERIFIED, user.verificationStatus)
        assertTrue("Đã xác minh" in user.badges)
    }

    @Test
    fun rejectKyc_requiresReason() = runBlocking {
        val store = FakeAdminStore()
        val moderation = FakeAdminModerationRepository(store)
        val pending = moderation.observeVerifications().first().first { it.status == VerificationStatus.PENDING }

        assertTrue(moderation.rejectVerification(pending.id, "demo_me", "   ") is AppResult.Error)
        assertTrue(moderation.rejectVerification(pending.id, "demo_me", "Ảnh CCCD bị mờ") is AppResult.Success)

        val updated = moderation.observeVerifications().first().first { it.id == pending.id }
        assertEquals(VerificationStatus.REJECTED, updated.status)
        assertEquals("Ảnh CCCD bị mờ", updated.rejectionReason)
    }

    @Test
    fun resolveReport_hideListingUpdatesListingAndLogsAction() = runBlocking {
        val store = FakeAdminStore()
        val moderation = FakeAdminModerationRepository(store)
        val management = FakeAdminManagementRepository(store)

        val listingReport = moderation.observeReports().first().first { it.targetType == "listing" }
        val res = moderation.resolveReport(listingReport.id, ModerationAction.HIDE_LISTING, "Dấu hiệu lừa đảo", "demo_me")
        assertTrue(res is AppResult.Success)

        val updatedReport = moderation.observeReports().first().first { it.id == listingReport.id }
        assertEquals("resolved", updatedReport.status)
        assertTrue(updatedReport.adminActionLog.contains("Ẩn tin đăng"))

        val updatedListing = management.observeListings().first().first { it.id == listingReport.targetId }
        assertEquals(ListingStatus.HIDDEN, updatedListing.status)
    }

    @Test
    fun management_crudUsersListingsCategoriesAndTemplates() = runBlocking {
        val store = FakeAdminStore()
        val management = FakeAdminManagementRepository(store)

        val user = management.observeUsers().first().first { it.role == UserRole.USER }
        management.toggleUserRole(user.uid)
        assertEquals(UserRole.ADMIN, management.observeUsers().first().first { it.uid == user.uid }.role)

        val addedCat = management.addCategory(CategoryType.AMENITY, "Ban công rộng")
        assertTrue(addedCat is AppResult.Success)
        val catId = (addedCat as AppResult.Success).data.id
        management.toggleCategoryActive(catId)
        assertFalse(management.observeCategories().first().first { it.id == catId }.isActive)
        management.deleteCategory(catId)
        assertTrue(management.observeCategories().first().none { it.id == catId })

        val addedTpl = management.addTemplate("Mẫu cao cấp", "Mô tả", "Chia theo đồng hồ", "23h-6h", "Tự do", "Cho phép mèo")
        assertTrue(addedTpl is AppResult.Success)
        val tplId = (addedTpl as AppResult.Success).data.id
        management.deleteTemplate(tplId)
        assertTrue(management.observeTemplates().first().none { it.id == tplId })
    }
}
