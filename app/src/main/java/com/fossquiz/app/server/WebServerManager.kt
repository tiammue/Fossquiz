package com.fossquiz.app.server

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class WebServerState(
    val isRunning: Boolean = false,
    val port: Int = NetworkUtils.DEFAULT_PORT,
    val urls: List<String> = emptyList(),
    val ips: List<String> = emptyList(),
    val errorMessage: String? = null,
)

object WebServerManager {
    private val _state = MutableStateFlow(WebServerState())
    val state: StateFlow<WebServerState> = _state.asStateFlow()

    fun start(context: Context, port: Int = NetworkUtils.DEFAULT_PORT) {
        val intent = Intent(context, WebServerService::class.java).apply {
            action = WebServerService.ACTION_START
            putExtra(WebServerService.EXTRA_PORT, port)
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isRunning = false,
                    errorMessage = e.message ?: "Failed to start background server service",
                )
            }
        }
    }

    fun stop(context: Context) {
        val intent = Intent(context, WebServerService::class.java).apply {
            action = WebServerService.ACTION_STOP
        }
        try {
            context.startService(intent)
        } catch (_: Exception) {}
    }

    internal fun onServerStarted(port: Int, ips: List<String>, urls: List<String>) {
        _state.update {
            it.copy(
                isRunning = true,
                port = port,
                ips = ips,
                urls = urls,
                errorMessage = null,
            )
        }
    }

    internal fun onServerStopped() {
        _state.update {
            it.copy(
                isRunning = false,
                errorMessage = null,
            )
        }
    }

    internal fun onServerError(message: String) {
        _state.update {
            it.copy(
                isRunning = false,
                errorMessage = message,
            )
        }
    }
}
