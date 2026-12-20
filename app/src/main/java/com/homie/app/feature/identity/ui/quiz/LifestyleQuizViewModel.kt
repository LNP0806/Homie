package com.homie.app.feature.identity.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LifestyleQuizViewModel @Inject constructor(
    private val lifestyleRepository: LifestyleProfileRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LifestyleQuizUiState())
    val uiState: StateFlow<LifestyleQuizUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            sessionRepository.state.flatMapLatest { session ->
                when (session) {
                    SessionState.SignedOut -> flowOf(null to null)
                    is SessionState.SignedIn -> lifestyleRepository.observeProfile(session.uid)
                        .take(1)
                        .catch { emit(null) }
                        .flatMapLatest { existing -> flowOf(session.uid to existing) }
                }
            }.collect { (uid, existing) ->
                if (uid == null) {
                    _uiState.update { it.copy(isLoading = false) }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            profile = existing ?: LifestyleProfile(uid = uid)
                        )
                    }
                }
            }
        }
    }

    fun nextStep() = _uiState.update {
        it.copy(currentStep = (it.currentStep + 1).coerceAtMost(it.totalSteps - 1))
    }

    fun previousStep() = _uiState.update {
        it.copy(currentStep = (it.currentStep - 1).coerceAtLeast(0))
    }

    fun updateProfile(transform: (LifestyleProfile) -> LifestyleProfile) {
        _uiState.update { it.copy(profile = transform(it.profile)) }
    }

    fun toggleDistrict(district: String) {
        updateProfile { p ->
            val updated = if (district in p.preferredDistricts) {
                p.preferredDistricts - district
            } else {
                p.preferredDistricts + district
            }
            p.copy(preferredDistricts = updated)
        }
    }

    fun save(onSaved: () -> Unit) {
        val current = _uiState.value
        if (current.isSaving) return
        val uid = sessionRepository.currentUserIdOrNull()
        if (uid == null) {
            _uiState.update { it.copy(userMessage = "Vui lòng đăng nhập trước khi lưu hồ sơ lối sống") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val toSave = current.profile.copy(uid = uid)
            when (val res = lifestyleRepository.saveProfile(toSave)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(isSaving = false, userMessage = "Đã lưu hồ sơ lối sống")
                    }
                    onSaved()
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
