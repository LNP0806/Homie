package com.homie.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.ui.session.MockLoginScreen
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.navigation.HomieApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val mainViewModel: MainViewModel = hiltViewModel()
            val isDarkMode by mainViewModel.isDarkMode.collectAsStateWithLifecycle()

            val session by mainViewModel.session.collectAsStateWithLifecycle()
            val mockLogin = mainViewModel.isMockLogin

            HomieTheme(darkTheme = isDarkMode) {
                if (mockLogin && session is SessionState.SignedOut) {
                    MockLoginScreen(onSignIn = mainViewModel::signInAsDemo)
                } else {
                    // Mock login only: re-key on uid so each sign-in starts a fresh NavController.
                    key(if (mockLogin) session else null) {
                        HomieApp(
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = mainViewModel::setDarkMode,
                            onSignOut = if (mockLogin) mainViewModel::signOut else null
                        )
                    }
                }
            }
        }
    }
}
