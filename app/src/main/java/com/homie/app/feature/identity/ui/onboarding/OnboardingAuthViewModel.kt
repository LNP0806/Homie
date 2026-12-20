package com.homie.app.feature.identity.ui.onboarding

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.homie.app.core.data.UserPreferencesRepository
import com.homie.app.core.di.DataSourceMode
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.identity.data.IdentityAuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class OnboardingAuthViewModel @Inject constructor(
    private val authRepository: IdentityAuthRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val dataSourceMode: DataSourceMode,
    private val firebaseAuth: FirebaseAuth?
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingAuthUiState(isFirebaseMode = dataSourceMode == DataSourceMode.FIREBASE)
    )
    val uiState: StateFlow<OnboardingAuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val completed = preferencesRepository.isOnboardingCompleted.first()
            if (completed) {
                _uiState.update { it.copy(showIntroPager = false) }
            }
        }
    }

    fun finishIntro() {
        _uiState.update { it.copy(showIntroPager = false) }
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    fun switchMode(mode: AuthMode) = _uiState.update { it.copy(authMode = mode) }
    fun onDisplayNameChange(value: String) = _uiState.update { it.copy(displayName = value) }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value) }
    fun onPhoneChange(value: String) = _uiState.update { it.copy(phoneInput = value) }
    fun resetPhoneOtpState() = _uiState.update {
        it.copy(otpVerificationId = null, otpErrorMessage = null, isSendingOtp = false)
    }
    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }

    fun submitAuth(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return
        val email = state.email.trim()
        val password = state.password
        val displayName = state.displayName.trim()
        val validationError = when {
            state.authMode == AuthMode.REGISTER && displayName.isBlank() -> "Vui lòng nhập họ tên hiển thị"
            email.isBlank() || !email.contains("@") || !email.contains(".") -> "Vui lòng nhập email hợp lệ"
            password.length < 6 -> "Mật khẩu cần tối thiểu 6 ký tự"
            else -> null
        }
        if (validationError != null) {
            _uiState.update { it.copy(userMessage = validationError) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val result = when (state.authMode) {
                AuthMode.SIGN_IN -> authRepository.signInWithEmail(email, password)
                AuthMode.REGISTER -> authRepository.registerWithEmail(
                    displayName = displayName,
                    email = email,
                    password = password
                )
            }
            when (result) {
                is AppResult.Success -> {
                    preferencesRepository.setOnboardingCompleted(true)
                    if (state.authMode == AuthMode.REGISTER) {
                        authRepository.sendEmailVerification()
                    }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            userMessage = if (state.authMode == AuthMode.SIGN_IN) {
                                "Đăng nhập thành công"
                            } else {
                                "Tạo tài khoản thành công. Vui lòng kiểm tra email xác thực."
                            }
                        )
                    }
                    onSuccess()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, userMessage = result.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun signInWithGoogle(activity: Activity?, onSuccess: () -> Unit) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            if (dataSourceMode == DataSourceMode.FIREBASE) {
                if (activity == null) {
                    _uiState.update {
                        it.copy(isSubmitting = false, userMessage = "Không tìm thấy Activity để mở Google Sign-In")
                    }
                    return@launch
                }
                val tokenResult = requestGoogleIdToken(activity)
                val idToken = tokenResult.getOrElse { err ->
                    _uiState.update {
                        it.copy(isSubmitting = false, userMessage = err.message ?: "Đăng nhập Google thất bại")
                    }
                    return@launch
                }
                completeGoogleSignIn(idToken, onSuccess)
            } else {
                completeGoogleSignIn("local_google_token", onSuccess)
            }
        }
    }

    private suspend fun completeGoogleSignIn(idToken: String, onSuccess: () -> Unit) {
        when (val res = authRepository.signInWithGoogleIdToken(idToken)) {
            is AppResult.Success -> {
                preferencesRepository.setOnboardingCompleted(true)
                _uiState.update {
                    it.copy(isSubmitting = false, userMessage = "Đăng nhập Google thành công")
                }
                onSuccess()
            }
            is AppResult.Error -> _uiState.update {
                it.copy(isSubmitting = false, userMessage = res.message)
            }
            AppResult.Loading -> Unit
        }
    }

    fun requestPhoneOtp(activity: Activity?, rawPhone: String, onAutoSignInSuccess: () -> Unit) {
        if (_uiState.value.isSendingOtp) return
        val normalized = normalizeVietnamPhone(rawPhone)
        if (!normalized.startsWith("+") || normalized.length < 10) {
            _uiState.update { it.copy(otpErrorMessage = "Số điện thoại không hợp lệ (ví dụ: 0912345678)") }
            return
        }

        if (dataSourceMode == DataSourceMode.FIREBASE && firebaseAuth != null) {
            if (activity == null) {
                _uiState.update { it.copy(otpErrorMessage = "Không tìm thấy Activity để xác thực SĐT") }
                return
            }
            _uiState.update { it.copy(isSendingOtp = true, otpVerificationId = null, otpErrorMessage = null) }
            startFirebasePhoneVerification(
                activity = activity,
                auth = firebaseAuth,
                rawPhone = normalized,
                onCodeSent = { verificationId ->
                    _uiState.update {
                        it.copy(
                            isSendingOtp = false,
                            otpVerificationId = verificationId,
                            userMessage = "Đã gửi mã OTP 6 số đến $normalized"
                        )
                    }
                },
                onAutoVerified = { credential ->
                    viewModelScope.launch {
                        runCatching {
                            firebaseAuth.signInWithCredential(credential).await()
                            authRepository.ensureCurrentUserDocument()
                        }
                            .onSuccess {
                                preferencesRepository.setOnboardingCompleted(true)
                                _uiState.update {
                                    it.copy(
                                        isSendingOtp = false,
                                        otpVerificationId = null,
                                        userMessage = "Xác thực SĐT tự động thành công"
                                    )
                                }
                                onAutoSignInSuccess()
                            }
                            .onFailure { err ->
                                _uiState.update {
                                    it.copy(
                                        isSendingOtp = false,
                                        otpErrorMessage = err.message ?: "Đăng nhập SĐT thất bại"
                                    )
                                }
                            }
                    }
                },
                onError = { message ->
                    _uiState.update { it.copy(isSendingOtp = false, otpErrorMessage = message) }
                }
            )
        } else {
            _uiState.update {
                it.copy(
                    isSendingOtp = false,
                    otpVerificationId = "local_verification_id",
                    userMessage = "Đã gửi mã OTP đến $normalized"
                )
            }
        }
    }

    fun verifyPhoneOtp(smsCode: String, onSuccess: () -> Unit) {
        val verificationId = _uiState.value.otpVerificationId
        if (verificationId.isNullOrBlank()) {
            _uiState.update { it.copy(userMessage = "Vui lòng bấm Gửi mã OTP trước") }
            return
        }
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (val res = authRepository.signInWithPhoneOtp(verificationId, smsCode)) {
                is AppResult.Success -> {
                    preferencesRepository.setOnboardingCompleted(true)
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            otpVerificationId = null,
                            userMessage = "Đăng nhập bằng SĐT thành công"
                        )
                    }
                    onSuccess()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, otpErrorMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun sendPasswordReset(email: String) {
        val trimmed = email.trim()
        if (trimmed.isBlank() || !trimmed.contains("@")) {
            _uiState.update { it.copy(userMessage = "Vui lòng nhập email hợp lệ để đặt lại mật khẩu") }
            return
        }
        viewModelScope.launch {
            when (val res = authRepository.sendPasswordReset(trimmed)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(userMessage = "Đã gửi email đặt lại mật khẩu tới $trimmed")
                }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun quickOfflineLogin(onSuccess: () -> Unit) {
        if (_uiState.value.isFirebaseMode) return
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
            _uiState.update { it.copy(userMessage = "Đăng nhập thành công") }
            onSuccess()
        }
    }
}
