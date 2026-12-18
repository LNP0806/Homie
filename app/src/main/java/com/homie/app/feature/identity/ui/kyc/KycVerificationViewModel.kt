package com.homie.app.feature.identity.ui.kyc

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.KycVerificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class KycVerificationViewModel @Inject constructor(
    private val kycRepository: KycVerificationRepository,
    private val profileRepository: IdentityProfileRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val uid: String
        get() = sessionRepository.currentUserIdOrNull() ?: DEMO_USER_ID

    private val _uiState = MutableStateFlow(KycVerificationUiState())
    val uiState: StateFlow<KycVerificationUiState> = _uiState.asStateFlow()

    init {
        observeKyc()
    }

    private fun observeKyc() {
        viewModelScope.launch {
            combine(
                profileRepository.observeUser(uid),
                kycRepository.observeLatestVerification(uid)
            ) { user, latest ->
                user to latest
            }.collect { (user, latest) ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        currentStatus = latest?.status ?: user?.verificationStatus ?: VerificationStatus.UNVERIFIED,
                        trustScore = user?.trustScore ?: 5.0,
                        latestRequest = latest,
                        studentEmail = state.studentEmail.ifBlank { latest?.studentEmail ?: "" },
                        idCardNumber = state.idCardNumber.ifBlank { latest?.idCardNumber ?: "" },
                        extractedFullName = state.extractedFullName.ifBlank {
                            latest?.extractedFullName ?: user?.displayName.orEmpty()
                        }
                    )
                }
            }
        }
    }

    fun onStudentEmailChange(v: String) = _uiState.update { it.copy(studentEmail = v) }
    fun onIdCardNumberChange(v: String) = _uiState.update { it.copy(idCardNumber = v.filter { ch -> ch.isDigit() }.take(12)) }
    fun onExtractedNameChange(v: String) = _uiState.update { it.copy(extractedFullName = v) }
    fun toggleFrontPhoto() = _uiState.update { it.copy(hasFrontIdPhoto = true, userMessage = "Đã chụp mặt trước CCCD") }
    fun toggleBackPhoto() = _uiState.update { it.copy(hasBackIdPhoto = true, userMessage = "Đã chụp mặt sau CCCD") }
    fun toggleSelfiePhoto() = _uiState.update { it.copy(hasSelfiePhoto = true, userMessage = "Đã chụp ảnh Selfie đối chiếu") }

    /** Runs real ML Kit OCR on a captured CCCD bitmap. */
    fun processFrontIdBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.update { it.copy(hasFrontIdPhoto = true, userMessage = "Đang quét OCR CCCD...") }
            runCatching { CccdOcrHelper.recognizeFromBitmap(bitmap) }
                .onSuccess { applyOcrResult(it) }
                .onFailure { err ->
                    _uiState.update { it.copy(userMessage = "Không đọc được ảnh: ${err.message}") }
                }
        }
    }

    /** Runs real ML Kit OCR on a CCCD image picked from gallery. */
    fun processFrontIdUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(hasFrontIdPhoto = true, userMessage = "Đang quét OCR CCCD...") }
            runCatching { CccdOcrHelper.recognizeFromUri(context, uri) }
                .onSuccess { applyOcrResult(it) }
                .onFailure { err ->
                    _uiState.update { it.copy(userMessage = "Không đọc được ảnh: ${err.message}") }
                }
        }
    }

    private fun applyOcrResult(result: CccdOcrResult) {
        _uiState.update { state ->
            val foundId = result.idCardNumber
            val foundName = result.fullName
            val msg = if (foundId != null || foundName != null) {
                "ML Kit OCR đã nhận diện thông tin CCCD"
            } else {
                "Đã chụp ảnh, không thấy rõ số CCCD — vui lòng nhập tay hoặc thử ảnh khác"
            }
            state.copy(
                idCardNumber = foundId ?: state.idCardNumber,
                extractedFullName = foundName ?: state.extractedFullName,
                userMessage = msg
            )
        }
    }

    /** Simulates ML Kit OCR extraction for quick emulator demos without a physical CCCD. */
    fun runOcrSample() {
        _uiState.update {
            it.copy(
                hasFrontIdPhoto = true,
                idCardNumber = "079203001234",
                extractedFullName = it.extractedFullName.ifBlank { "NGUYEN QUOC LOC" },
                userMessage = "OCR đã trích xuất số CCCD & họ tên"
            )
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val email = state.studentEmail.trim()
        if (email.isNotBlank() && (!email.contains("@") || (!email.contains(".edu", ignoreCase = true) && !email.contains("student", ignoreCase = true)))) {
            _uiState.update { it.copy(userMessage = "Email sinh viên cần có đuôi .edu hoặc domain student") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val request = VerificationRequest(
                userId = uid,
                studentEmail = email,
                idCardNumber = state.idCardNumber.trim(),
                extractedFullName = state.extractedFullName.trim(),
                frontIdImageUrl = if (state.hasFrontIdPhoto) "kyc://$uid/front.jpg" else "",
                backIdImageUrl = if (state.hasBackIdPhoto) "kyc://$uid/back.jpg" else "",
                selfieImageUrl = if (state.hasSelfiePhoto) "kyc://$uid/selfie.jpg" else ""
            )
            when (val res = kycRepository.submitVerification(request)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        currentStatus = VerificationStatus.PENDING,
                        latestRequest = res.data,
                        userMessage = "Đã gửi hồ sơ KYC. Đang chờ Admin duyệt."
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, userMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }
}
