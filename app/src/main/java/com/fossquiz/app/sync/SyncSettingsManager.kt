package com.fossquiz.app.sync

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class SyncSettingsManager(private val appContext: Context) {
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<SyncConfig> = _config.asStateFlow()

    fun currentConfig(): SyncConfig = _config.value

    fun saveConnection(serverUrl: String, syncToken: String, autoSyncEnabled: Boolean) {
        val cleanedUrl = normalizeServerUrl(serverUrl)
        val cleanedToken = syncToken.trim()
        val prev = _config.value
        val serverChanged = cleanedUrl != prev.serverUrl

        val next = prev.copy(
            serverUrl = cleanedUrl,
            syncToken = cleanedToken,
            autoSyncEnabled = autoSyncEnabled,
            lastServerSyncAt = if (serverChanged) 0L else prev.lastServerSyncAt,
            lastLocalPushAt = if (serverChanged) 0L else prev.lastLocalPushAt,
        )
        prefs.edit()
            .putString(KEY_SERVER_URL, next.serverUrl)
            .putString(KEY_SYNC_TOKEN, next.syncToken)
            .putBoolean(KEY_AUTO_SYNC, next.autoSyncEnabled)
            .putLong(KEY_LAST_SERVER_SYNC, next.lastServerSyncAt)
            .putLong(KEY_LAST_LOCAL_PUSH, next.lastLocalPushAt)
            .apply()
        _config.value = next
        SyncWorker.updatePeriodicSchedule(appContext, enabled = next.isConfigured && next.autoSyncEnabled)
    }

    fun updateSyncCursors(serverSyncAt: Long, localPushAt: Long) {
        val next = _config.value.copy(
            lastServerSyncAt = serverSyncAt,
            lastLocalPushAt = localPushAt,
        )
        prefs.edit()
            .putLong(KEY_LAST_SERVER_SYNC, serverSyncAt)
            .putLong(KEY_LAST_LOCAL_PUSH, localPushAt)
            .apply()
        _config.value = next
    }

    fun resetCursors() {
        updateSyncCursors(0L, 0L)
    }

    fun disconnect() {
        val next = _config.value.copy(
            serverUrl = "",
            syncToken = "",
            lastServerSyncAt = 0L,
            lastLocalPushAt = 0L,
        )
        prefs.edit()
            .remove(KEY_SERVER_URL)
            .remove(KEY_SYNC_TOKEN)
            .putLong(KEY_LAST_SERVER_SYNC, 0L)
            .putLong(KEY_LAST_LOCAL_PUSH, 0L)
            .apply()
        _config.value = next
        SyncWorker.updatePeriodicSchedule(appContext, enabled = false)
    }

    private fun loadConfig(): SyncConfig {
        var clientId = prefs.getString(KEY_CLIENT_ID, null).orEmpty()
        if (clientId.isBlank()) {
            clientId = "android-${UUID.randomUUID()}"
            prefs.edit().putString(KEY_CLIENT_ID, clientId).apply()
        }
        return SyncConfig(
            serverUrl = prefs.getString(KEY_SERVER_URL, null).orEmpty(),
            syncToken = prefs.getString(KEY_SYNC_TOKEN, null).orEmpty(),
            autoSyncEnabled = prefs.getBoolean(KEY_AUTO_SYNC, true),
            clientId = clientId,
            lastServerSyncAt = prefs.getLong(KEY_LAST_SERVER_SYNC, 0L),
            lastLocalPushAt = prefs.getLong(KEY_LAST_LOCAL_PUSH, 0L),
        )
    }

    companion object {
        private const val PREFS_NAME = "fossquiz_sync_settings"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_SYNC_TOKEN = "sync_token"
        private const val KEY_AUTO_SYNC = "auto_sync"
        private const val KEY_CLIENT_ID = "client_id"
        private const val KEY_LAST_SERVER_SYNC = "last_server_sync_at"
        private const val KEY_LAST_LOCAL_PUSH = "last_local_push_at"

        fun normalizeServerUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            return if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "http://$trimmed"
            }
        }
    }
}
