package com.fossquiz.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fossquiz.app.server.WebServerService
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
            FossquizTheme {
                FossquizNav(
                    repository = app.repository,
                    updateChecker = app.updateChecker,
                    startDestination = Routes.Home,
                    openRoute = pendingRoute,
                    onRouteConsumed = { pendingRoute = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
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
