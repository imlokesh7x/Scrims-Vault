package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.live.LiveSessionCoordinator
import com.example.ui.ScrimVaultMainScreen
import com.example.ui.theme.ScrimVaultTheme

class MainActivity : ComponentActivity() {

    private var deepLinkLobbyId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkLobbyId = intent?.getStringExtra(LiveSessionCoordinator.EXTRA_LOBBY_ID)

        val app = application as ScrimVaultApp
        setContent {
            val settings by app.repository.settings.collectAsStateWithLifecycle()
            ScrimVaultTheme(
                themeMode = settings.themeMode,
                accentPreset = settings.accentPreset
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    ScrimVaultMainScreen(
                        repository = app.repository,
                        deepLinkLobbyId = deepLinkLobbyId,
                        onConsumeDeepLink = { deepLinkLobbyId = null }
                    )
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
