package com.homie.app

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.ui.session.MockLoginScreen
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.call.CallManager
import com.homie.app.feature.matching.call.EXTRA_ANSWER_CALL
import com.homie.app.feature.matching.call.EXTRA_OPEN_CALL
import com.homie.app.navigation.HomieApp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableSharedFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Taps on the ongoing-call notification, forwarded to the nav host. */
    private val openCallRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    @Inject lateinit var callManager: CallManager

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleCallIntent(intent)
    }

    /** Notification taps: open the call screen, and "Trả lời" asks it to answer (permission flow included). */
    private fun handleCallIntent(intent: Intent) {
        if (!intent.getBooleanExtra(EXTRA_OPEN_CALL, false)) return
        openCallRequests.tryEmit(Unit)
        if (intent.getBooleanExtra(EXTRA_ANSWER_CALL, false)) callManager.requestAnswer()
        // An incoming call may wake and show the app over the lock screen; this is undone when the app stops.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
    }

    override fun onStop() {
        super.onStop()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(false)
            setTurnScreenOn(false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleCallIntent(intent)
        setContent {
            val mainViewModel: MainViewModel = hiltViewModel()
            val isDarkMode by mainViewModel.isDarkMode.collectAsStateWithLifecycle()

            LaunchedEffect(isDarkMode) {
                val style = if (isDarkMode) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            val session by mainViewModel.session.collectAsStateWithLifecycle()
            val mockLogin = mainViewModel.isMockLogin
            val requiresSignIn = mainViewModel.requiresSignIn

            HomieTheme(darkTheme = isDarkMode) {
                if (mockLogin && session is SessionState.SignedOut) {
                    MockLoginScreen(onSignIn = mainViewModel::signInAsDemo)
                } else {
                    // Mock login only: re-key on uid so each sign-in starts a fresh NavController.
                    key(if (mockLogin) session else null) {
                        HomieApp(
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = mainViewModel::setDarkMode,
                            onSignOut = if (requiresSignIn) mainViewModel::signOut else null,
                            // Real Firebase: signed-out users start at (and return to) the sign-in screen.
                            signedIn = !requiresSignIn || session is SessionState.SignedIn,
                            openCallRequests = openCallRequests
                        )
                    }
                }
            }
        }
    }
}
