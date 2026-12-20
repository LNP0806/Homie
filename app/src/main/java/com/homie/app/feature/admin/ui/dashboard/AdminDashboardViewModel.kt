package com.homie.app.feature.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.feature.admin.data.AdminAnalyticsRepository
import com.homie.app.feature.admin.data.TimeRangeFilter
import com.homie.app.feature.identity.data.IdentityProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AdminDashboardViewModel @Inject constructor(
    private val session: SessionRepository,
    private val profileRepository: IdentityProfileRepository,
    private val analyticsRepository: AdminAnalyticsRepository
) : ViewModel() {

    private val selectedRange = MutableStateFlow(TimeRangeFilter.WEEK)
    private val userMessage = MutableStateFlow<String?>(null)
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<AdminDashboardUiState> =
        combine(selectedRange, reload) { range, _ -> range }
            .flatMapLatest { range ->
                observeAdminAccess(session, profileRepository).flatMapLatest { access ->
                    when (access) {
                        AdminAccess.SignedOut -> flowOf(
                            AdminDashboardUiState(
                                isLoading = false,
                                selectedRange = range,
                                errorMessage = ADMIN_SIGNED_OUT_MESSAGE
                            )
                        )
                        AdminAccess.Forbidden -> flowOf(
                            AdminDashboardUiState(
                                isLoading = false,
                                selectedRange = range,
                                errorMessage = ADMIN_FORBIDDEN_MESSAGE
                            )
                        )
                        is AdminAccess.Allowed -> combine(
                            analyticsRepository.observeMetrics(range),
                            userMessage
                        ) { metrics, msg ->
                            AdminDashboardUiState(
                                isLoading = false,
                                selectedRange = range,
                                metrics = metrics,
                                userMessage = msg
                            )
                        }.catch {
                            emit(
                                AdminDashboardUiState(
                                    isLoading = false,
                                    selectedRange = range,
                                    errorMessage = it.message ?: "Không tải được thống kê Admin"
                                )
                            )
                        }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminDashboardUiState())

    fun selectRange(range: TimeRangeFilter) {
        selectedRange.value = range
    }

    fun onMessageShown() {
        userMessage.value = null
    }

    fun retry() = reload.update { it + 1 }
}
