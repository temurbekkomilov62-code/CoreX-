package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.ThemePreference
import com.example.data.UserSettings
import com.example.firebase.AuthScreen
import com.example.firebase.authStateFlow
import com.example.ui.ChatScreen
import com.example.ui.ChatViewModel
import com.example.ui.theme.ZiyoTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val container = AppContainer(applicationContext)

        setContent {
            val settings by container.preferencesRepository.settings.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
                initialValue = Firebase.auth.currentUser
            )

            val darkTheme = when (settings.theme) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            ZiyoTheme(
                darkTheme = darkTheme,
                accentStyle = settings.accentStyle
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val user = currentUser
                    if (user == null) {
                        AuthScreen(
                            onAuthSuccess = {
                                // AuthStateListener updates currentUser reactively.
                            }
                        )
                    } else {
                        val uid = user.uid
                        key(uid) {
                            val chatViewModel: ChatViewModel = viewModel(
                                key = uid,
                                factory = ChatViewModel.Factory(
                                    container = container,
                                    currentUserId = uid
                                )
                            )
                            ChatScreen(viewModel = chatViewModel)
                        }
                    }
                }
            }
        }
    }
}
