package com.homie.app.feature.identity.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LifestyleQuizViewModel @Inject constructor(
    private val lifestyleRepository: LifestyleProfileRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val uid: String
        get() = sessionRepository.currentUserIdOrNull() ?: DEMO_USER_ID

    private val _uiState = MutableStateFlow(LifestyleQuizUiState())
    val uiState: StateFlow<LifestyleQuizUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val existing = lifestyleRepository.observeProfile(uid).firstOrNull()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    profile = existing ?: LifestyleProfile(uid = uid)
                )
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
