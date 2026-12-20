package com.homie.app.feature.identity.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.NotificationRepository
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
class MyProfileViewModel @Inject constructor(
    private val profileRepository: IdentityProfileRepository,
    private val notificationRepository: NotificationRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MyProfileUiState())
    val uiState: StateFlow<MyProfileUiState> = _uiState.asStateFlow()

    init {
        observeProfile()
    }

    private fun observeProfile() {
        viewModelScope.launch {
            sessionRepository.state.flatMapLatest { session ->
                when (session) {
                    SessionState.SignedOut -> flowOf(null to 0)
                    is SessionState.SignedIn -> combine(
                        profileRepository.observeUser(session.uid)
                            .catch { emit(null) },
                        notificationRepository.observeNotifications(session.uid)
                            .catch { emit(emptyList()) }
                    ) { user, notifications ->
                        user to notifications.count { !it.isRead }
                    }
                }
            }.catch { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        userMessage = err.message ?: "Không tải được hồ sơ cá nhân"
                    )
                }
            }.collect { (user, unreadCount) ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        user = user,
                        unreadNotificationCount = unreadCount
                    )
                }
            }
        }
    }

    fun updateBasicInfo(
        displayName: String,
        schoolOrCompany: String,
        bio: String,
        hobbiesRaw: String,
        gender: String? = null
    ) {
        val current = _uiState.value.user ?: return
        if (_uiState.value.isSaving) return
        val trimmedName = displayName.trim()
        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(userMessage = "Họ tên không được để trống") }
            return
        }
        val hobbies = hobbiesRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val updated = current.copy(
                displayName = trimmedName,
                schoolOrCompany = schoolOrCompany.trim(),
                bio = bio.trim(),
                hobbies = hobbies,
                gender = gender?.trim()?.takeIf { it.isNotBlank() } ?: current.gender
            )
            when (val res = profileRepository.updateProfile(updated)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSaving = false, userMessage = "Đã cập nhật hồ sơ")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSaving = false, userMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun updateAvatar(avatarUrl: String) {
        val uid = sessionRepository.currentUserIdOrNull() ?: return
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val res = profileRepository.updateAvatar(uid, avatarUrl)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSaving = false, userMessage = "Đã cập nhật ảnh đại diện")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSaving = false, userMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun addPhoto(photoUrl: String) {
        val uid = sessionRepository.currentUserIdOrNull() ?: return
        if (_uiState.value.isSaving) return
        val trimmed = photoUrl.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(userMessage = "Vui lòng nhập hoặc chọn ảnh hợp lệ") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val res = profileRepository.addPhoto(uid, trimmed)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSaving = false, userMessage = "Đã thêm ảnh vào hồ sơ")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSaving = false, userMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun removePhoto(photoUrl: String) {
        val uid = sessionRepository.currentUserIdOrNull() ?: return
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val res = profileRepository.removePhoto(uid, photoUrl)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSaving = false, userMessage = "Đã xóa ảnh")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSaving = false, userMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }
}
