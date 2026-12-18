package com.homie.app.feature.identity.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.UserPreferencesRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.identity.data.IdentityAuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingAuthViewModel @Inject constructor(
    private val authRepository: IdentityAuthRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingAuthUiState())
    val uiState: StateFlow<OnboardingAuthUiState> = _uiState.asStateFlow()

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
    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }

    fun submitAuth(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val result = when (state.authMode) {
                AuthMode.SIGN_IN -> authRepository.signInWithEmail(state.email, state.password)
                AuthMode.REGISTER -> authRepository.registerWithEmail(
                    displayName = state.displayName,
                    email = state.email,
                    password = state.password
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

    fun signInWithGoogle(email: String, displayName: String, onSuccess: () -> Unit) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (val res = authRepository.signInWithGoogleDemoOrToken(email, displayName)) {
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
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            when (val res = authRepository.sendPasswordReset(email)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(userMessage = "Đã gửi email đặt lại mật khẩu tới $email")
                }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun quickDemoLogin(onSuccess: () -> Unit) {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
            _uiState.update { it.copy(userMessage = "Đăng nhập thành công") }
            onSuccess()
        }
    }
}
