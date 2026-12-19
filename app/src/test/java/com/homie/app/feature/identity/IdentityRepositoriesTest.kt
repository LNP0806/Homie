package com.homie.app.feature.identity

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.identity.data.fake.FakeIdentityAuthRepository
import com.homie.app.feature.identity.data.fake.FakeIdentityProfileRepository
import com.homie.app.feature.identity.data.fake.FakeIdentityStore
import com.homie.app.feature.identity.data.fake.FakeKycVerificationRepository
import com.homie.app.feature.identity.data.fake.FakeLifestyleProfileRepository
import com.homie.app.feature.identity.data.fake.FakeNotificationRepository
import com.homie.app.feature.identity.data.fake.FakePrivacyRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class IdentityRepositoriesTest {

    private lateinit var store: FakeIdentityStore
    private lateinit var profileRepo: FakeIdentityProfileRepository
    private lateinit var lifestyleRepo: FakeLifestyleProfileRepository
    private lateinit var authRepo: FakeIdentityAuthRepository
    private lateinit var kycRepo: FakeKycVerificationRepository
    private lateinit var notifRepo: FakeNotificationRepository
    private lateinit var privacyRepo: FakePrivacyRepository

    @Before
    fun setup() {
        store = FakeIdentityStore()
        profileRepo = FakeIdentityProfileRepository(store)
        lifestyleRepo = FakeLifestyleProfileRepository(store)
        authRepo = FakeIdentityAuthRepository(store)
        kycRepo = FakeKycVerificationRepository(store)
        notifRepo = FakeNotificationRepository(store)
        privacyRepo = FakePrivacyRepository(store)
    }

    @Test
    fun `updateProfile and addPhoto persist in store`() = runBlocking {
        val initial = profileRepo.observeUser(DEMO_USER_ID).first()!!
        val res = profileRepo.updateProfile(initial.copy(displayName = "Quốc Lộc"))
        assertTrue(res is AppResult.Success)
        assertEquals("Quốc Lộc", profileRepo.observeUser(DEMO_USER_ID).first()?.displayName)

        val addRes = profileRepo.addPhoto(DEMO_USER_ID, "https://example.com/p3.jpg")
        assertTrue(addRes is AppResult.Success)
        assertTrue("https://example.com/p3.jpg" in profileRepo.observeUser(DEMO_USER_ID).first()!!.photoUrls)
    }

    @Test
    fun `saveProfile updates lifestyle profile`() = runBlocking {
        val updated = LifestyleProfile(uid = DEMO_USER_ID, sleepSchedule = 0.9, cleanliness = 0.95)
        val res = lifestyleRepo.saveProfile(updated)
        assertTrue(res is AppResult.Success)
        assertEquals(0.9, lifestyleRepo.observeProfile(DEMO_USER_ID).first()!!.sleepSchedule, 0.001)
    }

    @Test
    fun `auth validation rejects invalid email or short password`() = runBlocking {
        assertTrue(authRepo.signInWithEmail("bad-email", "123456") is AppResult.Error)
        assertTrue(authRepo.signInWithEmail("loc@homie.vn", "123") is AppResult.Error)
        assertTrue(authRepo.registerWithEmail("Lộc", "loc@homie.vn", "123456") is AppResult.Success)
    }

    @Test
    fun `submitVerification sets status pending`() = runBlocking {
        val req = VerificationRequest(
            userId = DEMO_USER_ID,
            studentEmail = "23120292@student.hcmus.edu.vn",
            idCardNumber = "079203001234",
            extractedFullName = "NGUYEN QUOC LOC"
        )
        val res = kycRepo.submitVerification(req)
        assertTrue(res is AppResult.Success)
        assertEquals(VerificationStatus.PENDING, kycRepo.observeLatestVerification(DEMO_USER_ID).first()?.status)
        assertEquals(VerificationStatus.PENDING, profileRepo.observeUser(DEMO_USER_ID).first()?.verificationStatus)
    }

    @Test
    fun `notifications markAllAsRead and privacy unblock work`() = runBlocking {
        notifRepo.markAllAsRead(DEMO_USER_ID)
        val unread = notifRepo.observeNotifications(DEMO_USER_ID).first().count { !it.isRead }
        assertEquals(0, unread)

        val blocked = privacyRepo.observeBlockedUsers(DEMO_USER_ID).first()
        assertFalse(blocked.isEmpty())
        privacyRepo.unblockUser(blocked.first().id)
        assertTrue(privacyRepo.observeBlockedUsers(DEMO_USER_ID).first().isEmpty())
    }

    @Test
    fun `updateAvatar, deleteAllNotifications, reportUser and google sign-in work`() = runBlocking {
        val avatarRes = profileRepo.updateAvatar(DEMO_USER_ID, "https://example.com/avatar.jpg")
        assertTrue(avatarRes is AppResult.Success)
        assertEquals("https://example.com/avatar.jpg", profileRepo.observeUser(DEMO_USER_ID).first()?.avatarUrl)

        assertTrue(authRepo.sendEmailVerification() is AppResult.Success)
        assertTrue(authRepo.signInWithGoogleIdToken("") is AppResult.Error)
        assertTrue(authRepo.signInWithGoogleIdToken("valid_google_id_token") is AppResult.Success)
        assertTrue(authRepo.signInWithPhoneOtp("vid_1", "123") is AppResult.Error)
        assertTrue(authRepo.signInWithPhoneOtp("vid_1", "123456") is AppResult.Success)

        assertTrue(notifRepo.deleteAllNotifications(DEMO_USER_ID) is AppResult.Success)
        assertTrue(notifRepo.observeNotifications(DEMO_USER_ID).first().isEmpty())

        assertTrue(privacyRepo.reportUser(DEMO_USER_ID, DEMO_USER_ID, "spam", "") is AppResult.Error)
        assertTrue(privacyRepo.reportUser(DEMO_USER_ID, "demo_linh", "Spam", "Chi tiết") is AppResult.Success)
    }

    @Test
    fun `kyc rejects invalid id card number or blank name`() = runBlocking {
        val shortId = VerificationRequest(
            userId = DEMO_USER_ID,
            idCardNumber = "123",
            extractedFullName = "NGUYEN QUOC LOC"
        )
        assertTrue(kycRepo.submitVerification(shortId) is AppResult.Error)

        val blankName = VerificationRequest(
            userId = DEMO_USER_ID,
            idCardNumber = "079203001234",
            extractedFullName = "  "
        )
        assertTrue(kycRepo.submitVerification(blankName) is AppResult.Error)
    }
}
