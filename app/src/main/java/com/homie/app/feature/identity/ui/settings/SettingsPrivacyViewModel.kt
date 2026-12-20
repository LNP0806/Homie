package com.homie.app.feature.identity.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.UserPreferencesRepository
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.identity.data.IdentityAuthRepository
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import com.homie.app.feature.identity.data.NotificationPreferences
import com.homie.app.feature.identity.data.NotificationRepository
import com.homie.app.feature.identity.data.PrivacyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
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
            sessionRepository.state.flatMapLatest { session ->
                when (session) {
                    SessionState.SignedOut -> prefsFlow.flatMapLatest { prefs ->
                        flowOf(Triple(null, emptyList(), prefs))
                    }
                    is SessionState.SignedIn -> combine(
                        profileRepository.observeUser(session.uid).catch { emit(null) },
                        privacyRepository.observeBlockedUsers(session.uid).catch { emit(emptyList()) },
                        prefsFlow
                    ) { user, blocked, prefs ->
                        Triple(user, blocked, prefs)
                    }
                }
            }.catch { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        userMessage = err.message ?: "Không tải được cài đặt"
                    )
                }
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
        val uid = sessionRepository.currentUserIdOrNull() ?: return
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
        val uid = sessionRepository.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            val user = runCatching { profileRepository.observeUser(uid).firstOrNull() }.getOrNull()
            val lifestyle = runCatching { lifestyleRepository.observeProfile(uid).firstOrNull() }.getOrNull()
            val notifCount = runCatching { notificationRepository.observeNotifications(uid).firstOrNull()?.size }.getOrNull() ?: 0
            val districts = lifestyle?.preferredDistricts
                ?.joinToString(", ") { "\"${escapeJsonString(it)}\"" }
                .orEmpty()
            val json = buildString {
                appendLine("{")
                appendLine("  \"uid\": \"${escapeJsonString(uid)}\",")
                appendLine("  \"displayName\": \"${escapeJsonString(user?.displayName.orEmpty())}\",")
                appendLine("  \"email\": \"${escapeJsonString(user?.email.orEmpty())}\",")
                appendLine("  \"schoolOrCompany\": \"${escapeJsonString(user?.schoolOrCompany.orEmpty())}\",")
                appendLine("  \"verificationStatus\": \"${escapeJsonString(user?.verificationStatus.orEmpty())}\",")
                appendLine("  \"trustScore\": ${user?.trustScore ?: 5.0},")
                appendLine("  \"budgetVnd\": [${lifestyle?.minBudgetVnd ?: 0}, ${lifestyle?.maxBudgetVnd ?: 0}],")
                appendLine("  \"preferredDistricts\": [$districts],")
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
        if (newPassword.length < 6) {
            _uiState.update { it.copy(userMessage = "Mật khẩu mới cần có ít nhất 6 ký tự.") }
            return
        }
        viewModelScope.launch {
            when (val res = authRepository.changePassword(newPassword)) {
                is AppResult.Success -> _uiState.update { it.copy(userMessage = "Đã cập nhật mật khẩu") }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        val uid = sessionRepository.currentUserIdOrNull() ?: return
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

    fun signOut(onSignedOut: () -> Unit = {}) {
        sessionRepository.signOut()
        onSignedOut()
    }

    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }
}

internal fun escapeJsonString(raw: String): String = buildString(raw.length + 8) {
    raw.forEach { ch ->
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\b' -> append("\\b")
            '\u000C' -> append("\\f")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (ch.code < 0x20) {
                append("\\u%04x".format(ch.code))
            } else {
                append(ch)
            }
        }
    }
}
