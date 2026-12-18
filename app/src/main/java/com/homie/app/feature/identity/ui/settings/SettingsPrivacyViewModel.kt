package com.homie.app.feature.identity.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.identity.data.IdentityAuthRepository
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.NotificationPreferences
import com.homie.app.feature.identity.data.PrivacyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsPrivacyViewModel @Inject constructor(
    private val profileRepository: IdentityProfileRepository,
    private val privacyRepository: PrivacyRepository,
    private val authRepository: IdentityAuthRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val uid: String
        get() = sessionRepository.currentUserIdOrNull() ?: DEMO_USER_ID

    private val _uiState = MutableStateFlow(SettingsPrivacyUiState())
    val uiState: StateFlow<SettingsPrivacyUiState> = _uiState.asStateFlow()

    init {
        observe()
    }

    private fun observe() {
        viewModelScope.launch {
            combine(
                profileRepository.observeUser(uid),
                privacyRepository.observeBlockedUsers(uid)
            ) { user, blocked ->
                user to blocked
            }.collect { (user, blocked) ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isProfileVisible = user?.isProfileVisible ?: true,
                        blockedUsers = blocked
                    )
                }
            }
        }
    }

    fun toggleProfileVisibility(visible: Boolean) {
        viewModelScope.launch {
            when (val res = profileRepository.updateProfileVisibility(uid, visible)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        isProfileVisible = visible,
                        userMessage = if (visible) "Hồ sơ đang hiển thị" else "Đã ẩn hồ sơ khỏi tìm kiếm"
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun updateNotificationPrefs(transform: (NotificationPreferences) -> NotificationPreferences) {
        _uiState.update { it.copy(notificationPrefs = transform(it.notificationPrefs)) }
    }

    fun setLanguage(lang: String) {
        _uiState.update {
            it.copy(
                language = lang,
                userMessage = if (lang == "vi") "Đã chọn Tiếng Việt" else "Switched to English"
            )
        }
    }

    fun unblockUser(blockId: String) {
        viewModelScope.launch {
            when (val res = privacyRepository.unblockUser(blockId)) {
                is AppResult.Success -> _uiState.update { it.copy(userMessage = "Đã bỏ chặn người dùng") }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun changePassword(newPassword: String) {
        viewModelScope.launch {
            when (val res = authRepository.changePassword(newPassword)) {
                is AppResult.Success -> _uiState.update { it.copy(userMessage = "Đã cập nhật mật khẩu") }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (val res = authRepository.deleteAccount(uid)) {
                is AppResult.Success -> {
                    sessionRepository.signOut()
                    onDeleted()
                }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        sessionRepository.signOut()
        onSignedOut()
    }

    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }
}
