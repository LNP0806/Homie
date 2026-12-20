package com.homie.app.feature.identity.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.identity.data.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    init {
        observe()
    }

    private fun observe() {
        viewModelScope.launch {
            sessionRepository.state.flatMapLatest { session ->
                when (session) {
                    SessionState.SignedOut -> flowOf(emptyList())
                    is SessionState.SignedIn -> notificationRepository.observeNotifications(session.uid)
                        .catch { err ->
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    userMessage = err.message ?: "Không tải được danh sách thông báo"
                                )
                            }
                            emit(emptyList())
                        }
                }
            }.collect { list ->
                _uiState.update { it.copy(isLoading = false, allNotifications = list) }
            }
        }
    }

    fun selectCategory(category: String) =
        _uiState.update { it.copy(selectedCategory = category) }

    fun markAsRead(id: String) {
        viewModelScope.launch {
            notificationRepository.markAsRead(id)
        }
    }

    fun markAllAsRead() {
        val uid = sessionRepository.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            when (val res = notificationRepository.markAllAsRead(uid)) {
                is AppResult.Success -> _uiState.update { it.copy(userMessage = "Đã đánh dấu tất cả đã đọc") }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            when (val res = notificationRepository.deleteNotification(id)) {
                is AppResult.Success -> _uiState.update { it.copy(userMessage = "Đã xóa thông báo") }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun deleteAll() {
        val uid = sessionRepository.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            when (val res = notificationRepository.deleteAllNotifications(uid)) {
                is AppResult.Success -> _uiState.update { it.copy(userMessage = "Đã xóa tất cả thông báo") }
                is AppResult.Error -> _uiState.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }
}
