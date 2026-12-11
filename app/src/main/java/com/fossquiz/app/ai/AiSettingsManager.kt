package com.fossquiz.app.ai

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AiSettingsManager(appContext: Context) {
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadActiveConfig())
    val config: StateFlow<AiConfig> = _config.asStateFlow()

    fun currentConfig(): AiConfig = _config.value

    fun savedConfigForProvider(preset: AiProviderPreset): AiConfig {
        val id = preset.id
        val key = prefs.getString(providerKey(id, "api_key"), null).orEmpty()
        val baseUrl = prefs.getString(providerKey(id, "base_url"), null)
            ?.takeIf { it.isNotBlank() }
            ?: preset.defaultBaseUrl
        val model = prefs.getString(providerKey(id, "model"), null)
            ?.takeIf { it.isNotBlank() }
            ?: preset.defaultModel
        val format = prefs.getString(providerKey(id, "api_format"), null)
            ?.let { AiApiFormat.fromId(it) }
            ?: preset.apiFormat
        return AiConfig(
            providerId = id,
            apiKey = key,
            baseUrl = baseUrl,
            model = model,
            apiFormat = format,
        )
    }

    fun saveConfig(config: AiConfig) {
        val preset = AiProviderPreset.fromId(config.providerId)
        val cleaned = config.copy(
            providerId = preset.id,
            apiKey = config.apiKey.trim(),
            baseUrl = config.baseUrl.trim(),
            model = config.model.trim(),
        )
        prefs.edit()
            .putString(KEY_ACTIVE_PROVIDER, cleaned.providerId)
            .putString(providerKey(cleaned.providerId, "api_key"), cleaned.apiKey)
            .putString(providerKey(cleaned.providerId, "base_url"), cleaned.baseUrl)
            .putString(providerKey(cleaned.providerId, "model"), cleaned.model)
            .putString(providerKey(cleaned.providerId, "api_format"), cleaned.apiFormat.id)
            .apply()
        _config.value = cleaned
    }

    fun clearActiveApiKey() {
        val current = _config.value
        saveConfig(current.copy(apiKey = ""))
    }

    private fun loadActiveConfig(): AiConfig {
        val activeId = prefs.getString(KEY_ACTIVE_PROVIDER, AiProviderPreset.OPENAI.id)
        val preset = AiProviderPreset.fromId(activeId)
        return savedConfigForProvider(preset)
    }

    private fun providerKey(providerId: String, field: String): String =
        "provider_${providerId}_$field"

    companion object {
        private const val PREFS_NAME = "fossquiz_ai_settings"
        private const val KEY_ACTIVE_PROVIDER = "active_provider"
    }
}
