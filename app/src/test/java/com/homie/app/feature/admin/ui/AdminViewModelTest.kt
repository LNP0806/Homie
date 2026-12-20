package com.homie.app.feature.admin.ui

import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.feature.admin.data.CategoryType
import com.homie.app.feature.admin.data.TimeRangeFilter
import com.homie.app.feature.admin.data.fake.FakeAdminAnalyticsRepository
import com.homie.app.feature.admin.data.fake.FakeAdminManagementRepository
import com.homie.app.feature.admin.data.fake.FakeAdminModerationRepository
import com.homie.app.feature.admin.data.fake.FakeAdminStore
import com.homie.app.feature.identity.data.fake.FakeIdentityProfileRepository
import com.homie.app.feature.identity.data.fake.FakeIdentityStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModelTest {

    private val session = DemoSessionRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun dashboard_switchesTimeRangeAndLoadsMetrics() = runTest {
        val store = FakeAdminStore()
        val identityStore = FakeIdentityStore()
        val vm = AdminDashboardViewModel(
            session,
            FakeIdentityProfileRepository(identityStore),
            FakeAdminAnalyticsRepository(store, identityStore)
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertFalse(vm.uiState.value.isLoading)
        assertEquals(TimeRangeFilter.WEEK, vm.uiState.value.selectedRange)

        vm.selectRange(TimeRangeFilter.MONTH)
        assertEquals(TimeRangeFilter.MONTH, vm.uiState.value.selectedRange)
        assertTrue(vm.uiState.value.metrics.totalUsers > 0)
    }

    @Test
    fun moderation_approvesPendingKycAndDecrementsQueueCount() = runTest {
        val store = FakeAdminStore()
        val identityStore = FakeIdentityStore()
        val vm = AdminModerationViewModel(
            session,
            FakeIdentityProfileRepository(identityStore),
            FakeAdminModerationRepository(store, identityStore)
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val pendingBefore = vm.uiState.value.pendingKycCount
        val targetId = vm.uiState.value.verifications.first().id

        vm.approveKyc(targetId)
        assertEquals(pendingBefore - 1, vm.uiState.value.pendingKycCount)
    }

    @Test
    fun management_filtersScamListingsAndAddsCategory() = runTest {
        val store = FakeAdminStore()
        val identityStore = FakeIdentityStore()
        val vm = AdminManagementViewModel(
            session,
            FakeIdentityProfileRepository(identityStore),
            FakeAdminManagementRepository(store)
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.selectTab(ManagementTab.LISTINGS)
        vm.toggleOnlyScamFlagged()
        assertTrue(vm.uiState.value.filteredListings.all { it.aiScamFlagged })
        assertTrue(vm.uiState.value.filteredListings.isNotEmpty())

        val catsBefore = vm.uiState.value.categories.size
        vm.addCategory(CategoryType.DISTRICT, "Quận 7")
        assertEquals(catsBefore + 1, vm.uiState.value.categories.size)
    }
}
