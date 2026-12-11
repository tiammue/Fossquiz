package com.fossquiz.app.ai

enum class AiApiFormat(val id: String, val label: String) {
    OPENAI_COMPATIBLE("openai", "OpenAI-compatible"),
    ANTHROPIC("anthropic", "Anthropic"),
    GEMINI("gemini", "Google Gemini"),
    ;

    companion object {
        fun fromId(id: String?): AiApiFormat =
            entries.firstOrNull { it.id == id } ?: OPENAI_COMPATIBLE
    }
}

enum class AiProviderPreset(
    val id: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val apiFormat: AiApiFormat,
    val keyHint: String,
) {
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
        keyHint = "sk-...",
    ),
    ANTHROPIC(
        id = "anthropic",
        displayName = "Anthropic (Claude)",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-haiku-4-5",
        apiFormat = AiApiFormat.ANTHROPIC,
        keyHint = "sk-ant-...",
    ),
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        apiFormat = AiApiFormat.GEMINI,
        keyHint = "AIza...",
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "openai/gpt-4o-mini",
        apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
        keyHint = "sk-or-...",
    ),
    GROQ(
        id = "groq",
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
        keyHint = "gsk_...",
    ),
    MISTRAL(
        id = "mistral",
        displayName = "Mistral",
        defaultBaseUrl = "https://api.mistral.ai/v1",
        defaultModel = "mistral-small-latest",
        apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
        keyHint = "Mistral API key",
    ),
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
        keyHint = "sk-...",
    ),
    XAI(
        id = "xai",
        displayName = "xAI (Grok)",
        defaultBaseUrl = "https://api.x.ai/v1",
        defaultModel = "grok-3-mini",
        apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
        keyHint = "xai-...",
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom provider",
        defaultBaseUrl = "",
        defaultModel = "",
        apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
        keyHint = "Your API key",
    ),
    ;

    companion object {
        fun fromId(id: String?): AiProviderPreset =
            entries.firstOrNull { it.id == id } ?: OPENAI
    }
}

data class AiConfig(
    val providerId: String = AiProviderPreset.OPENAI.id,
    val apiKey: String = "",
    val baseUrl: String = AiProviderPreset.OPENAI.defaultBaseUrl,
    val model: String = AiProviderPreset.OPENAI.defaultModel,
    val apiFormat: AiApiFormat = AiProviderPreset.OPENAI.apiFormat,
) {
    val preset: AiProviderPreset
        get() = AiProviderPreset.fromId(providerId)

    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()

    val providerDisplayName: String
        get() = preset.displayName
}

enum class AiVocabAction {
    FIX_ALL,
    ADD_LAUTSCHRIFT,
    FIX_AND_LAUTSCHRIFT,
}

enum class LautschriftTarget {
    LANGUAGE_A,
    LANGUAGE_B,
    BOTH,
}

data class AiVocabCardInput(
    val id: String,
    val languageA: String,
    val languageB: String,
    val notes: String,
)

data class AiVocabResult(
    val languageAName: String? = null,
    val languageBName: String? = null,
    val cards: List<AiVocabCardInput>,
)
