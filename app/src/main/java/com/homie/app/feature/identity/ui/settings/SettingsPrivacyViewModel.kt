package com.homie.app.feature.identity.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.UserPreferencesRepository
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.identity.data.IdentityAuthRepository
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import com.homie.app.feature.identity.data.NotificationPreferences
import com.homie.app.feature.identity.data.NotificationRepository
import com.homie.app.feature.identity.data.PrivacyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsPrivacyViewModel @Inject constructor(
    private val profileRepository: IdentityProfileRepository,
    private val lifestyleRepository: LifestyleProfileRepository,
    private val notificationRepository: NotificationRepository,
    private val privacyRepository: PrivacyRepository,
    private val authRepository: IdentityAuthRepository,
    private val preferencesRepository: UserPreferencesRepository,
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
            val prefsFlow = combine(
                preferencesRepository.language,
                preferencesRepository.notifMatch,
                preferencesRepository.notifChat,
                preferencesRepository.notifAppointment,
                preferencesRepository.notifHousehold
            ) { lang, match, chat, appt, household ->
                lang to NotificationPreferences(
                    matchAlerts = match,
                    chatMessages = chat,
                    appointments = appt,
                    householdUpdates = household
                )
            }
            combine(
                profileRepository.observeUser(uid),
                privacyRepository.observeBlockedUsers(uid),
                prefsFlow
            ) { user, blocked, (lang, notifPrefs) ->
                Triple(user, blocked, lang to notifPrefs)
            }.collect { (user, blocked, prefs) ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isProfileVisible = user?.isProfileVisible ?: true,
                        language = prefs.first,
                        notificationPrefs = prefs.second,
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
        val updated = transform(_uiState.value.notificationPrefs)
        _uiState.update { it.copy(notificationPrefs = updated) }
        viewModelScope.launch {
            preferencesRepository.setNotifMatch(updated.matchAlerts)
            preferencesRepository.setNotifChat(updated.chatMessages)
            preferencesRepository.setNotifAppointment(updated.appointments)
            preferencesRepository.setNotifHousehold(updated.householdUpdates)
        }
    }

    fun setLanguage(lang: String) {
        _uiState.update {
            it.copy(
                language = lang,
                userMessage = if (lang == "vi") "Đã chọn Tiếng Việt" else "Switched to English"
            )
        }
        viewModelScope.launch {
            preferencesRepository.setLanguage(lang)
        }
    }

    fun exportPersonalData() {
        viewModelScope.launch {
            val user = profileRepository.observeUser(uid).firstOrNull()
            val lifestyle = lifestyleRepository.observeProfile(uid).firstOrNull()
            val notifCount = notificationRepository.observeNotifications(uid).firstOrNull()?.size ?: 0
            val json = buildString {
                appendLine("{")
                appendLine("  \"uid\": \"$uid\",")
                appendLine("  \"displayName\": \"${user?.displayName.orEmpty()}\",")
                appendLine("  \"email\": \"${user?.email.orEmpty()}\",")
                appendLine("  \"schoolOrCompany\": \"${user?.schoolOrCompany.orEmpty()}\",")
                appendLine("  \"verificationStatus\": \"${user?.verificationStatus.orEmpty()}\",")
                appendLine("  \"trustScore\": ${user?.trustScore ?: 5.0},")
                appendLine("  \"budgetVnd\": [${lifestyle?.minBudgetVnd ?: 0}, ${lifestyle?.maxBudgetVnd ?: 0}],")
                appendLine("  \"preferredDistricts\": [${lifestyle?.preferredDistricts?.joinToString { "\"$it\"" }.orEmpty()}],")
                appendLine("  \"notificationsCount\": $notifCount")
                append("}")
            }
            _uiState.update { it.copy(exportedDataJson = json) }
        }
    }

    fun dismissExportDialog() = _uiState.update { it.copy(exportedDataJson = null) }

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
