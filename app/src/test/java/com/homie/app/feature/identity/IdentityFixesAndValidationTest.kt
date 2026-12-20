package com.homie.app.feature.identity

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.identity.data.fake.FakeIdentityProfileRepository
import com.homie.app.feature.identity.data.fake.FakeIdentityStore
import com.homie.app.feature.identity.data.fake.FakeKycVerificationRepository
import com.homie.app.feature.identity.ui.kyc.CccdOcrHelper
import com.homie.app.feature.identity.ui.kyc.KycVerificationViewModel
import com.homie.app.feature.identity.ui.kyc.SelfieFaceVerifier
import com.homie.app.feature.identity.ui.kyc.isValidStudentEmail
import com.homie.app.feature.identity.ui.onboarding.normalizeVietnamPhone
import com.homie.app.feature.identity.ui.settings.escapeJsonString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IdentityFixesAndValidationTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun normalizeVietnamPhone_formatsValidAndRejectsInvalid() {
        assertEquals("+84912345678", normalizeVietnamPhone("0912 345-678"))
        assertEquals("+84912345678", normalizeVietnamPhone("+84 (912) 345.678"))
        assertEquals("+84912345678", normalizeVietnamPhone("84912345678"))
        assertEquals("", normalizeVietnamPhone("09123"))
        assertEquals("", normalizeVietnamPhone("abc0912345678"))
        assertEquals("", normalizeVietnamPhone("+84abc456789"))
        assertEquals("", normalizeVietnamPhone(""))
    }

    @Test
    fun cccdOcr_excludesVietnameseDiacriticHeadersAndParsesSpacedId() {
        val sample = """
            CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM
            Độc lập - Tự do - Hạnh phúc
            CĂN CƯỚC CÔNG DÂN
            Số / No.: 079 202 014 589
            Họ và tên / Full name:
            NGUYỄN VĂN AN
            Ngày sinh: 15/08/2003
        """.trimIndent()

        val result = CccdOcrHelper.parseCccdText(sample)
        assertTrue(result.looksLikeIdCard)
        assertEquals("079202014589", result.idCardNumber)
        assertEquals("NGUYỄN VĂN AN", result.fullName)
        assertEquals("15/08/2003", result.dateOfBirth)
    }

    @Test
    fun cccdOcr_headerOnlyTextDoesNotExtractHeaderAsFullName() {
        val sample = """
            CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM
            ĐỘC LẬP TỰ DO HẠNH PHÚC
            CĂN CƯỚC CÔNG DÂN
        """.trimIndent()

        val result = CccdOcrHelper.parseCccdText(sample)
        assertNull(result.fullName)
    }

    @Test
    fun selfieVerifier_rejectsPitchNullEyesMultiFaceAndPassesValidFace() {
        assertFalse(SelfieFaceVerifier.evaluateFace(0, 0f, 0f, 0f, 0.9f, 0.9f).passed)
        assertFalse(SelfieFaceVerifier.evaluateFace(2, 0f, 0f, 0f, 0.9f, 0.9f).passed)
        assertFalse(SelfieFaceVerifier.evaluateFace(1, 30f, 0f, 0f, 0.9f, 0.9f).passed)
        assertFalse(SelfieFaceVerifier.evaluateFace(1, 0f, 25f, 0f, 0.9f, 0.9f).passed)
        assertFalse(SelfieFaceVerifier.evaluateFace(1, 0f, 0f, 25f, 0.9f, 0.9f).passed)
        assertFalse(SelfieFaceVerifier.evaluateFace(1, 0f, 0f, 0f, null, 0.9f).passed)
        assertFalse(SelfieFaceVerifier.evaluateFace(1, 0f, 0f, 0f, 0.9f, null).passed)
        assertFalse(SelfieFaceVerifier.evaluateFace(1, 0f, 0f, 0f, 0.2f, 0.9f).passed)
        assertTrue(SelfieFaceVerifier.evaluateFace(1, 5f, -5f, 3f, 0.85f, 0.9f).passed)
    }

    @Test
    fun isValidStudentEmail_checksDomainNotLocalPart() {
        assertTrue(isValidStudentEmail("22120001@student.hcmus.edu.vn"))
        assertTrue(isValidStudentEmail("an.nguyen@hcmut.edu.vn"))
        assertTrue(isValidStudentEmail("an@mit.edu"))
        assertTrue(isValidStudentEmail("an@sv.uit.vn"))
        assertFalse(isValidStudentEmail("student@gmail.com"))
        assertFalse(isValidStudentEmail("edu@gmail.com"))
        assertFalse(isValidStudentEmail("a b@hcmus.edu.vn"))
        assertFalse(isValidStudentEmail("bad@..edu.vn"))
        assertFalse(isValidStudentEmail("noatsign.edu.vn"))
    }

    @Test
    fun escapeJsonString_escapesQuotesBackslashesAndControlChars() {
        val input = "Anh \"A\" \\ B\nLine2\tTab\r"
        assertEquals("Anh \\\"A\\\" \\\\ B\\nLine2\\tTab\\r", escapeJsonString(input))
    }

    @Test
    fun kycViewModel_blocksSubmitWhenPendingOrSignedOut() = runTest {
        val store = FakeIdentityStore()
        store.verifications.update {
            listOf(
                VerificationRequest(
                    id = "kyc_pending",
                    userId = DEMO_USER_ID,
                    status = VerificationStatus.PENDING,
                    frontIdImageUrl = "f",
                    backIdImageUrl = "b",
                    selfieImageUrl = "s"
                )
            )
        }
        val session = DemoSessionRepository(mockLogin = true).apply { signInAsDemo() }
        val vm = KycVerificationViewModel(
            kycRepository = FakeKycVerificationRepository(store),
            profileRepository = FakeIdentityProfileRepository(store),
            sessionRepository = session
        )

        val countBefore = store.verifications.value.size
        vm.submit()
        assertEquals(countBefore, store.verifications.value.size)
        assertNotNull(vm.uiState.value.userMessage)
        assertTrue(vm.uiState.value.userMessage!!.contains("chờ duyệt"))

        session.signOut()
        vm.onMessageShown()
        vm.submit()
        assertEquals(countBefore, store.verifications.value.size)
        assertNotNull(vm.uiState.value.userMessage)
        assertTrue(vm.uiState.value.userMessage!!.contains("đăng nhập"))
    }
}
