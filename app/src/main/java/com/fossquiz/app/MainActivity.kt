package com.fossquiz.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.fossquiz.app.server.WebServerService
import com.fossquiz.app.ui.FossquizNav
import com.fossquiz.app.ui.theme.FossquizTheme

class MainActivity : ComponentActivity() {
    private var openWebServerOnStart: Boolean = false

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
        openWebServerOnStart = intent.getBooleanExtra(WebServerService.EXTRA_OPEN_WEB_SERVER, false)
        val app = application as FossquizApp
        setContent {
            FossquizTheme {
                FossquizNav(
                    repository = app.repository,
                    updateChecker = app.updateChecker,
                    startDestination = if (openWebServerOnStart) "webserver" else "home",
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}
