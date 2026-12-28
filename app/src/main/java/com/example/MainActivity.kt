package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.cloud.FirebaseSafety
import com.example.data.cloud.GoogleAuthHelper
import com.example.live.LiveSessionCoordinator
import com.example.ui.ScrimVaultMainScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.theme.ScrimVaultTheme
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var deepLinkLobbyId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkLobbyId = intent?.getStringExtra(LiveSessionCoordinator.EXTRA_LOBBY_ID)

        val app = application as ScrimVaultApp

        setContent {
            val settings by app.repository.settings.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            var firebaseAuth by remember { mutableStateOf(FirebaseSafety.safeAuth(this@MainActivity)) }
            var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser) }

            DisposableEffect(firebaseAuth) {
                val activeAuth = firebaseAuth
                if (activeAuth == null) {
                    onDispose { }
                } else {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    activeAuth.addAuthStateListener(listener)
                    onDispose {
                        activeAuth.removeAuthStateListener(listener)
                    }
                }
            }

            ScrimVaultTheme(
                themeMode = settings.themeMode,
                accentPreset = settings.accentPreset
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    val user = currentUser
                    if (firebaseAuth == null) {
                        ScrimVaultMainScreen(
                            repository = app.repository,
                            cloudSyncManager = app.cloudSyncManager,
                            currentUser = null,
                            deepLinkLobbyId = deepLinkLobbyId,
                            onConsumeDeepLink = { deepLinkLobbyId = null },
                            onRetryCloudAuth = {
                                val retried = FirebaseSafety.safeAuth(this@MainActivity)
                                firebaseAuth = retried
                                retried != null
                            },
                            onSignOut = {}
                        )
                    } else if (user == null) {
                        AuthGateScreen(
                            onSignedIn = { signedInUser ->
                                currentUser = signedInUser
                            }
                        )
                    } else {
                        key(user.uid) {
                            ScrimVaultMainScreen(
                                repository = app.repository,
                                cloudSyncManager = app.cloudSyncManager,
                                currentUser = user,
                                deepLinkLobbyId = deepLinkLobbyId,
                                onConsumeDeepLink = { deepLinkLobbyId = null },
                                onRetryCloudAuth = { true },
                                onSignOut = {
                                    scope.launch {
                                        GoogleAuthHelper.signOut(this@MainActivity) {
                                            app.repository.onLobbyMutated = null
                                            app.repository.onLobbyDeleted = null
                                            app.repository.onSettingsMutated = null
                                            app.cloudSyncManager.clearStatusOnSignOut()
                                        }
                                        currentUser = null
                                    }
                                }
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
        intent.getStringExtra(LiveSessionCoordinator.EXTRA_LOBBY_ID)?.let {
            deepLinkLobbyId = it
        }
    }
}
