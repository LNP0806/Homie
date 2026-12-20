package com.homie.app.feature.identity.ui.kyc

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.KycVerificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class KycVerificationViewModel @Inject constructor(
    private val kycRepository: KycVerificationRepository,
    private val profileRepository: IdentityProfileRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private var hydratedKey: String? = null

    private val _uiState = MutableStateFlow(KycVerificationUiState())
    val uiState: StateFlow<KycVerificationUiState> = _uiState.asStateFlow()

    init {
        observeKyc()
    }

    private fun observeKyc() {
        viewModelScope.launch {
            sessionRepository.state.flatMapLatest { session ->
                when (session) {
                    SessionState.SignedOut -> {
                        hydratedKey = null
                        flowOf(Triple<String?, com.homie.app.core.model.User?, VerificationRequest?>(null, null, null))
                    }
                    is SessionState.SignedIn -> combine(
                        profileRepository.observeUser(session.uid).catch { emit(null) },
                        kycRepository.observeLatestVerification(session.uid).catch { emit(null) }
                    ) { user, latest ->
                        Triple(session.uid, user, latest)
                    }
                }
            }.catch { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        userMessage = err.message ?: "Không tải được trạng thái KYC"
                    )
                }
            }.collect { (uid, user, latest) ->
                if (uid == null) {
                    _uiState.update { it.copy(isLoading = false) }
                    return@collect
                }
                val newKey = "$uid:${latest?.id.orEmpty()}"
                val shouldHydrate = hydratedKey != newKey
                if (shouldHydrate) {
                    hydratedKey = newKey
                }
                _uiState.update { state ->
                    val status = latest?.status ?: user?.verificationStatus ?: VerificationStatus.UNVERIFIED
                    val resolvedSelfie = if (shouldHydrate) {
                        latest?.selfieImageUrl?.takeIf { it.isNotBlank() }
                    } else {
                        state.selfieUri
                    }
                    val needsReselfieHint = shouldHydrate &&
                        !resolvedSelfie.isNullOrBlank() &&
                        !state.selfieFaceVerified &&
                        status != VerificationStatus.PENDING &&
                        status != VerificationStatus.VERIFIED
                    state.copy(
                        isLoading = false,
                        currentStatus = status,
                        trustScore = user?.trustScore ?: 5.0,
                        latestRequest = latest,
                        studentEmail = if (shouldHydrate) latest?.studentEmail.orEmpty() else state.studentEmail,
                        idCardNumber = if (shouldHydrate) latest?.idCardNumber.orEmpty() else state.idCardNumber,
                        extractedFullName = if (shouldHydrate) {
                            latest?.extractedFullName?.ifBlank { user?.displayName.orEmpty() }
                                ?: user?.displayName.orEmpty()
                        } else {
                            state.extractedFullName
                        },
                        frontIdUri = if (shouldHydrate) latest?.frontIdImageUrl?.takeIf { it.isNotBlank() } else state.frontIdUri,
                        backIdUri = if (shouldHydrate) latest?.backIdImageUrl?.takeIf { it.isNotBlank() } else state.backIdUri,
                        selfieUri = resolvedSelfie,
                        selfieVerificationNote = if (needsReselfieHint) {
                            "Vui lòng chụp hoặc chọn lại ảnh Selfie để hệ thống xác minh khuôn mặt trước khi gửi lại."
                        } else {
                            state.selfieVerificationNote
                        }
                    )
                }
            }
        }
    }

    fun onStudentEmailChange(v: String) = _uiState.update { it.copy(studentEmail = v) }
    fun onIdCardNumberChange(v: String) = _uiState.update { it.copy(idCardNumber = v.filter(Char::isDigit).take(12)) }
    fun onExtractedNameChange(v: String) = _uiState.update { it.copy(extractedFullName = v) }

    fun processFrontIdBitmap(context: Context, bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingImage = true, userMessage = "Đang quét OCR mặt trước CCCD...") }
            runCatching {
                val uri = CccdOcrHelper.saveBitmapToKycCache(context, bitmap, "front")
                val ocr = CccdOcrHelper.recognizeFromBitmap(bitmap)
                uri to ocr
            }.onSuccess { (uri, ocr) ->
                applyOcrResult(uri.toString(), ocr)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isProcessingImage = false, userMessage = "Không đọc được ảnh CCCD: ${err.message}")
                }
            }
        }
    }

    fun processFrontIdUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingImage = true, userMessage = "Đang quét OCR mặt trước CCCD...") }
            runCatching { CccdOcrHelper.recognizeFromUri(context, uri) }
                .onSuccess { ocr -> applyOcrResult(uri.toString(), ocr) }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isProcessingImage = false, userMessage = "Không đọc được ảnh CCCD: ${err.message}")
                    }
                }
        }
    }

    private fun applyOcrResult(uriStr: String, result: CccdOcrResult) {
        _uiState.update { state ->
            val foundId = result.idCardNumber
            val foundName = result.fullName
            val foundDob = result.dateOfBirth
            val note = when {
                foundId != null && foundName != null -> "OCR đã đọc số CCCD & họ tên thành công."
                foundId != null -> "OCR đã đọc số CCCD ($foundId). Vui lòng kiểm tra lại họ tên."
                result.looksLikeIdCard -> "Đã nhận ảnh CCCD nhưng chữ hơi mờ. Vui lòng kiểm tra/nhập tay."
                else -> "Cảnh báo: ảnh chưa rõ phôi CCCD. Hãy chụp rõ nét, đủ sáng để Admin duyệt nhanh."
            }
            state.copy(
                isProcessingImage = false,
                frontIdUri = uriStr,
                idCardNumber = foundId ?: state.idCardNumber,
                extractedFullName = foundName ?: state.extractedFullName,
                dateOfBirth = foundDob ?: state.dateOfBirth,
                idCardOcrNote = note,
                userMessage = note
            )
        }
    }

    fun processBackIdBitmap(context: Context, bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingImage = true) }
            runCatching { CccdOcrHelper.saveBitmapToKycCache(context, bitmap, "back") }
                .onSuccess { uri ->
                    _uiState.update {
                        it.copy(
                            isProcessingImage = false,
                            backIdUri = uri.toString(),
                            userMessage = "Đã lưu ảnh mặt sau CCCD"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isProcessingImage = false, userMessage = "Lỗi lưu ảnh mặt sau: ${err.message}")
                    }
                }
        }
    }

    fun processBackIdUri(uri: Uri) {
        _uiState.update {
            it.copy(backIdUri = uri.toString(), userMessage = "Đã chọn ảnh mặt sau CCCD")
        }
    }

    fun processSelfieBitmap(context: Context, bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingImage = true, userMessage = "Đang xác minh khuôn mặt Selfie...") }
            runCatching {
                val uri = CccdOcrHelper.saveBitmapToKycCache(context, bitmap, "selfie")
                val faceResult = SelfieFaceVerifier.verifyBitmap(bitmap)
                uri to faceResult
            }.onSuccess { (uri, faceResult) ->
                _uiState.update {
                    it.copy(
                        isProcessingImage = false,
                        selfieUri = uri.toString(),
                        selfieFaceVerified = faceResult.passed,
                        selfieVerificationNote = faceResult.summary,
                        userMessage = faceResult.summary
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isProcessingImage = false,
                        selfieFaceVerified = false,
                        selfieVerificationNote = "Lỗi nhận diện khuôn mặt: ${err.message}",
                        userMessage = "Lỗi nhận diện khuôn mặt: ${err.message}"
                    )
                }
            }
        }
    }

    fun processSelfieUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingImage = true, userMessage = "Đang xác minh khuôn mặt Selfie...") }
            runCatching { SelfieFaceVerifier.verifyUri(context, uri) }
                .onSuccess { faceResult ->
                    _uiState.update {
                        it.copy(
                            isProcessingImage = false,
                            selfieUri = uri.toString(),
                            selfieFaceVerified = faceResult.passed,
                            selfieVerificationNote = faceResult.summary,
                            userMessage = faceResult.summary
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isProcessingImage = false,
                            selfieFaceVerified = false,
                            selfieVerificationNote = "Lỗi nhận diện khuôn mặt: ${err.message}",
                            userMessage = "Lỗi nhận diện khuôn mặt: ${err.message}"
                        )
                    }
                }
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val uid = sessionRepository.currentUserIdOrNull()
        if (uid == null) {
            _uiState.update { it.copy(userMessage = "Vui lòng đăng nhập để gửi hồ sơ xác minh.") }
            return
        }
        if (state.currentStatus == VerificationStatus.PENDING) {
            _uiState.update { it.copy(userMessage = "Hồ sơ KYC của bạn đang chờ duyệt.") }
            return
        }
        if (state.currentStatus == VerificationStatus.VERIFIED) {
            _uiState.update { it.copy(userMessage = "Tài khoản của bạn đã được xác minh.") }
            return
        }
        val email = state.studentEmail.trim()
        if (email.isNotBlank() && !isValidStudentEmail(email)) {
            _uiState.update { it.copy(userMessage = "Email sinh viên cần có đuôi .edu hoặc domain student hợp lệ") }
            return
        }
        val front = state.frontIdUri.orEmpty()
        val back = state.backIdUri.orEmpty()
        val selfie = state.selfieUri.orEmpty()
        if (front.isBlank() || back.isBlank() || selfie.isBlank()) {
            _uiState.update { it.copy(userMessage = "Vui lòng chụp/chọn đủ 3 ảnh: Mặt trước CCCD, Mặt sau CCCD và Selfie") }
            return
        }
        if (!state.selfieFaceVerified) {
            _uiState.update { it.copy(userMessage = "Ảnh Selfie chưa vượt qua kiểm tra khuôn mặt. Vui lòng chụp lại rõ mặt.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val request = VerificationRequest(
                userId = uid,
                studentEmail = email,
                idCardNumber = state.idCardNumber.trim(),
                extractedFullName = state.extractedFullName.trim(),
                frontIdImageUrl = front,
                backIdImageUrl = back,
                selfieImageUrl = selfie
            )
            when (val res = kycRepository.submitVerification(request)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        currentStatus = VerificationStatus.PENDING,
                        latestRequest = res.data,
                        userMessage = "Đã tải ảnh lên và gửi hồ sơ KYC. Đang chờ Admin đối chiếu duyệt."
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

internal fun isValidStudentEmail(raw: String): Boolean {
    val email = raw.trim()
    if (email.isBlank() || email.any(Char::isWhitespace)) return false
    val parts = email.split("@")
    if (parts.size != 2) return false
    val local = parts[0]
    val domain = parts[1].lowercase()
    if (local.isBlank() || domain.isBlank() || !domain.contains('.')) return false
    if (domain.startsWith('.') || domain.endsWith('.')) return false
    val labels = domain.split('.')
    if (labels.any { it.isBlank() }) return false
    return domain.endsWith(".edu") ||
        domain.contains(".edu.") ||
        labels.any { it == "student" || it == "students" || it == "sv" }
}
