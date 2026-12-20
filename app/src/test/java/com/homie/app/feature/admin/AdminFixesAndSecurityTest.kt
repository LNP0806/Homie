package com.homie.app.feature.admin

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.UserRole
import com.homie.app.feature.admin.data.ModerationAction
import com.homie.app.feature.admin.data.fake.FakeAdminAnalyticsRepository
import com.homie.app.feature.admin.data.fake.FakeAdminManagementRepository
import com.homie.app.feature.admin.data.fake.FakeAdminModerationRepository
import com.homie.app.feature.admin.data.fake.FakeAdminStore
import com.homie.app.feature.admin.ui.AdminDashboardViewModel
import com.homie.app.feature.admin.ui.AdminManagementViewModel
import com.homie.app.feature.admin.ui.AdminModerationViewModel
import com.homie.app.feature.identity.data.fake.FakeIdentityProfileRepository
import com.homie.app.feature.identity.data.fake.FakeIdentityStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminFixesAndSecurityTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun nonAdminIdentityStore(): FakeIdentityStore = FakeIdentityStore().apply {
        users.update { list ->
            list.map { if (it.uid == DEMO_USER_ID) it.copy(role = UserRole.USER) else it }
        }
    }

    @Test
    fun allAdminViewModels_blockNonAdminAndSignedOutSessions() = runTest {
        val adminStore = FakeAdminStore()
        val regularIdentityStore = nonAdminIdentityStore()
        val profileRepo = FakeIdentityProfileRepository(regularIdentityStore)
        val session = DemoSessionRepository(mockLogin = true).apply { signInAsDemo() }

        val dashboardVm = AdminDashboardViewModel(
            session,
            profileRepo,
            FakeAdminAnalyticsRepository(adminStore, regularIdentityStore)
        )
        val moderationVm = AdminModerationViewModel(
            session,
            profileRepo,
            FakeAdminModerationRepository(adminStore, regularIdentityStore)
        )
        val managementVm = AdminManagementViewModel(
            session,
            profileRepo,
            FakeAdminManagementRepository(adminStore)
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { dashboardVm.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { moderationVm.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { managementVm.uiState.collect {} }

        assertTrue(dashboardVm.uiState.value.errorMessage!!.contains("không có quyền"))
        assertTrue(moderationVm.uiState.value.errorMessage!!.contains("không có quyền"))
        assertTrue(managementVm.uiState.value.errorMessage!!.contains("không có quyền"))
        assertTrue(managementVm.uiState.value.users.isEmpty())

        // Signed-out should also be blocked cleanly with sign-in prompt
        session.signOut()
        assertTrue(dashboardVm.uiState.value.errorMessage!!.contains("đăng nhập"))
        assertTrue(moderationVm.uiState.value.errorMessage!!.contains("đăng nhập"))
        assertTrue(managementVm.uiState.value.errorMessage!!.contains("đăng nhập"))
    }

    @Test
    fun adminManagement_blocksSelfRoleToggleSelfVisibilityAndSelfDelete() = runTest {
        val adminStore = FakeAdminStore()
        val identityStore = FakeIdentityStore()
        val session = DemoSessionRepository()
        val vm = AdminManagementViewModel(
            session,
            FakeIdentityProfileRepository(identityStore),
            FakeAdminManagementRepository(adminStore)
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(DEMO_USER_ID, vm.uiState.value.currentUserId)
        val selfBefore = vm.uiState.value.users.first { it.uid == DEMO_USER_ID }

        vm.toggleUserRole(DEMO_USER_ID)
        assertEquals(selfBefore.role, vm.uiState.value.users.first { it.uid == DEMO_USER_ID }.role)
        assertTrue(vm.uiState.value.userMessage!!.contains("chính bạn"))

        vm.toggleUserVisibility(DEMO_USER_ID)
        assertEquals(selfBefore.isProfileVisible, vm.uiState.value.users.first { it.uid == DEMO_USER_ID }.isProfileVisible)

        vm.deleteUser(DEMO_USER_ID)
        assertTrue(vm.uiState.value.users.any { it.uid == DEMO_USER_ID })
    }

    @Test
    fun adminModeration_warnUserSendsWarningNotificationAndRejectsInvalidHideListing() = runTest {
        val adminStore = FakeAdminStore()
        val identityStore = FakeIdentityStore()
        val repo = FakeAdminModerationRepository(adminStore, identityStore)

        // rep_2 targets user demo_an -> HIDE_LISTING must fail
        val invalidHide = repo.resolveReport("rep_2", ModerationAction.HIDE_LISTING, "note", DEMO_USER_ID)
        assertTrue(invalidHide is AppResult.Error)

        // WARN_USER on user report sends warning notification to demo_an
        val warnUser = repo.resolveReport("rep_2", ModerationAction.WARN_USER, "Không spam môi giới", DEMO_USER_ID)
        assertTrue(warnUser is AppResult.Success)
        assertTrue(
            adminStore.state.value.notifications.any {
                it.userId == "demo_an" && it.title.contains("Cảnh cáo")
            }
        )

        // WARN_USER on listing report rep_1 (lst_3 owned by demo_duc) warns listing owner demo_duc
        val warnListingOwner = repo.resolveReport("rep_1", ModerationAction.WARN_USER, "Kiểm tra lại giá phòng", DEMO_USER_ID)
        assertTrue(warnListingOwner is AppResult.Success)
        assertTrue(
            adminStore.state.value.notifications.any {
                it.userId == "demo_duc" && it.title.contains("Cảnh cáo")
            }
        )
    }

    @Test
    fun adminModeration_filtersPendingAndRejectsBlankReason() = runTest {
        val adminStore = FakeAdminStore()
        val identityStore = FakeIdentityStore()
        val vm = AdminModerationViewModel(
            DemoSessionRepository(),
            FakeIdentityProfileRepository(identityStore),
            FakeAdminModerationRepository(adminStore, identityStore)
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val firstId = vm.uiState.value.verifications.first().id
        val pendingBefore = vm.uiState.value.pendingKycCount

        vm.rejectKyc(firstId, "   ")
        assertEquals(pendingBefore, vm.uiState.value.pendingKycCount)
        assertNotNull(vm.uiState.value.userMessage)

        vm.approveKyc(firstId)
        vm.setOnlyPendingKyc(true)
        assertEquals(pendingBefore - 1, vm.uiState.value.visibleVerifications.size)
        assertFalse(vm.uiState.value.visibleVerifications.any { it.id == firstId })
    }
}
