package com.fossquiz.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fossquiz.app.data.ThemeMode
import com.fossquiz.app.server.WebServerService
import com.fossquiz.app.sync.SyncPairingUri
import com.fossquiz.app.ui.FossquizNav
import com.fossquiz.app.ui.Routes
import com.fossquiz.app.ui.theme.FossquizTheme

class MainActivity : ComponentActivity() {
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
            ),
        )
        super.onCreate(savedInstanceState)
        handleIntent(intent)

        val app = application as FossquizApp
        setContent {
            val themeMode by app.appSettings.themeMode.collectAsState()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                onDispose {}
            }
            FossquizTheme(themeMode = themeMode) {
                FossquizNav(
                    repository = app.repository,
                    spanishRepository = app.spanishRepository,
                    updateChecker = app.updateChecker,
                    appSettings = app.appSettings,
                    aiSettingsManager = app.aiSettingsManager,
                    aiClient = app.aiClient,
                    syncSettingsManager = app.syncSettingsManager,
                    syncManager = app.syncManager,
                    startDestination = Routes.Home,
                    openRoute = pendingRoute,
                    onRouteConsumed = { pendingRoute = null },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as? FossquizApp)?.syncManager?.scheduleResumeSync()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val pairing = SyncPairingUri.parse(intent.dataString)
        if (pairing != null) {
            val (url, token) = pairing
            (application as? FossquizApp)?.syncManager?.pairAndSyncAsync(url, token)
            pendingRoute = Routes.Settings
            return
        }
        if (intent.getBooleanExtra(WebServerService.EXTRA_OPEN_WEB_SERVER, false)) {
            pendingRoute = Routes.WebServer
            return
        }
        val dest = intent.getStringExtra(EXTRA_DESTINATION)
        if (!dest.isNullOrBlank()) {
            pendingRoute = dest
        }
    }

    companion object {
        const val EXTRA_DESTINATION = "extra_destination"
    }
}
