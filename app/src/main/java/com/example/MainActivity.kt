package com.example

import android.content.Intent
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
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.ThemePreference
import com.example.data.UserSettings
import com.example.firebase.AuthScreen
import com.example.firebase.authStateFlow
import com.example.firebase.isFirebaseConfigured
import com.example.ui.ChatScreen
import com.example.ui.ChatViewModel
import com.example.ui.LaunchAction
import com.example.ui.LaunchActionParser
import com.example.ui.theme.ZiyoTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

class MainActivity : ComponentActivity() {
    private val pendingLaunchAction = MutableStateFlow<LaunchAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        if (savedInstanceState == null) {
            LaunchActionParser.parse(intent)?.let { pendingLaunchAction.value = it }
        }

        enableEdgeToEdge()

        val container = AppContainer(applicationContext)
        val firebaseReady = isFirebaseConfigured(applicationContext)

        setContent {
            val settings by container.preferencesRepository.settings.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val authFlow = remember(firebaseReady) {
                if (firebaseReady) Firebase.auth.authStateFlow() else flowOf(null)
            }
            val currentUser by authFlow.collectAsStateWithLifecycle(
                initialValue = if (firebaseReady) Firebase.auth.currentUser else null
            )
            val launchAction by pendingLaunchAction.collectAsStateWithLifecycle()

            val darkTheme = when (settings.theme) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            ZiyoTheme(
                darkTheme = darkTheme,
                accentStyle = settings.accentStyle,
                uiScale = settings.uiScale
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
                            ChatScreen(
                                viewModel = chatViewModel,
                                pendingLaunchAction = launchAction,
                                onConsumeLaunchAction = { pendingLaunchAction.value = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        LaunchActionParser.parse(intent)?.let { pendingLaunchAction.value = it }
    }
}
