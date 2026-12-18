package com.homie.app.feature.identity.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MyProfileViewModel @Inject constructor(
    private val profileRepository: IdentityProfileRepository,
    private val notificationRepository: NotificationRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val uid: String
        get() = sessionRepository.currentUserIdOrNull() ?: DEMO_USER_ID

    private val _uiState = MutableStateFlow(MyProfileUiState())
    val uiState: StateFlow<MyProfileUiState> = _uiState.asStateFlow()

    init {
        observeProfile()
    }

    private fun observeProfile() {
        viewModelScope.launch {
            combine(
                profileRepository.observeUser(uid),
                notificationRepository.observeNotifications(uid)
            ) { user, notifications ->
                user to notifications.count { !it.isRead }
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
        hobbiesRaw: String
    ) {
        val current = _uiState.value.user ?: return
        val hobbies = hobbiesRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val updated = current.copy(
                displayName = displayName.trim().ifBlank { current.displayName },
                schoolOrCompany = schoolOrCompany.trim(),
                bio = bio.trim(),
                hobbies = hobbies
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
        viewModelScope.launch {
            when (val res = profileRepository.updateAvatar(uid, avatarUrl)) {
                is AppResult.Success -> _uiState.update { it.copy(userMessage = "Đã cập nhật ảnh đại diện") }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun addPhoto(photoUrl: String) {
        viewModelScope.launch {
            when (val res = profileRepository.addPhoto(uid, photoUrl)) {
                is AppResult.Success -> _uiState.update { it.copy(userMessage = "Đã thêm ảnh vào hồ sơ") }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun removePhoto(photoUrl: String) {
        viewModelScope.launch {
            when (val res = profileRepository.removePhoto(uid, photoUrl)) {
                is AppResult.Success -> _uiState.update { it.copy(userMessage = "Đã xóa ảnh") }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }
}
