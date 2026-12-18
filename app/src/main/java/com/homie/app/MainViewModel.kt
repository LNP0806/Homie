package com.homie.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.UserPreferencesRepository
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    val isDarkMode: StateFlow<Boolean> = preferencesRepository.isDarkMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    val session: StateFlow<SessionState> = sessionRepository.state
    val isMockLogin: Boolean get() = sessionRepository.isMockLogin
    val requiresSignIn: Boolean get() = sessionRepository.requiresSignIn

    fun signInAsDemo() = sessionRepository.signInAsDemo()

    fun signOut() = sessionRepository.signOut()

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDarkMode(enabled)
        }
    }
}
