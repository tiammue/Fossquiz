package com.fossquiz.app.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

class AiClient(
    private val transport: HttpTransport = UrlConnectionTransport,
) {
    fun interface HttpTransport {
        fun post(url: String, headers: Map<String, String>, body: String): HttpResponse
    }

    data class HttpResponse(
        val code: Int,
        val body: String,
    )

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        allowTrailingComma = true
    }

    suspend fun testConnection(config: AiConfig): Result<String> = withContext(Dispatchers.IO) {
        try {
            validateConfig(config)
            val reply = sendCompletion(
                config = config,
                systemPrompt = "You are a connectivity test. Reply with a short OK.",
                userPrompt = "Reply with OK.",
                maxTokens = 32,
            )
            Result.success(reply.trim().ifBlank { "OK" })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun processVocabulary(
        config: AiConfig,
        action: AiVocabAction,
        lautschriftTarget: LautschriftTarget = LautschriftTarget.LANGUAGE_A,
        title: String,
        languageAName: String,
        languageBName: String,
        cards: List<AiVocabCardInput>,
        onProgress: (completedBatches: Int, totalBatches: Int) -> Unit = { _, _ -> },
    ): Result<AiVocabResult> = withContext(Dispatchers.IO) {
        try {
            validateConfig(config)
            val nonEmptyCards = cards.filter { it.languageA.isNotBlank() || it.languageB.isNotBlank() }
            if (nonEmptyCards.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Add at least one card before using AI."))
            }

            val batches = nonEmptyCards.chunked(BATCH_SIZE)
            val updatedById = LinkedHashMap<String, AiVocabCardInput>()
            var suggestedLangA: String? = null
            var suggestedLangB: String? = null

            onProgress(0, batches.size)

            for ((batchIndex, batch) in batches.withIndex()) {
                coroutineContext.ensureActive()
                val systemPrompt = buildSystemPrompt(action, lautschriftTarget)
                val userPrompt = buildUserPrompt(
                    action = action,
                    lautschriftTarget = lautschriftTarget,
                    title = title,
                    languageAName = languageAName,
                    languageBName = languageBName,
                    cards = batch,
                    inferLanguageNames = batchIndex == 0 &&
                        action != AiVocabAction.ADD_LAUTSCHRIFT &&
                        (isGenericLanguageName(languageAName) || isGenericLanguageName(languageBName)),
                )
                val rawReply = sendCompletion(
                    config = config,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    maxTokens = 8192,
                )
                val parsed = parseVocabResponse(
                    raw = rawReply,
                    originalCards = batch,
                    action = action,
                )
                if (suggestedLangA == null && !parsed.languageAName.isNullOrBlank()) {
                    suggestedLangA = parsed.languageAName
                }
                if (suggestedLangB == null && !parsed.languageBName.isNullOrBlank()) {
                    suggestedLangB = parsed.languageBName
                }
                for (card in parsed.cards) {
                    updatedById[card.id] = card
                }
                onProgress(batchIndex + 1, batches.size)
            }

            val merged = cards.map { original -> updatedById[original.id] ?: original }
            Result.success(
                AiVocabResult(
                    languageAName = suggestedLangA,
                    languageBName = suggestedLangB,
                    cards = merged,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun validateConfig(config: AiConfig) {
        if (config.apiKey.isBlank()) {
            throw IllegalStateException("No API key configured. Add one in Settings.")
        }
        if (config.baseUrl.isBlank()) {
            throw IllegalStateException("No endpoint base URL configured. Check Settings.")
        }
        if (config.model.isBlank()) {
            throw IllegalStateException("No model name configured. Check Settings.")
        }
        val trimmedUrl = config.baseUrl.trim()
        if (!trimmedUrl.startsWith("https://", ignoreCase = true) &&
            !trimmedUrl.startsWith("http://", ignoreCase = true)
        ) {
            throw IllegalStateException("Base URL must start with https://")
        }
    }

    internal fun resolveEndpointUrl(config: AiConfig): String {
        val base = config.baseUrl.trim().trimEnd('/')
        return when (config.apiFormat) {
            AiApiFormat.OPENAI_COMPATIBLE -> {
                if (base.endsWith("/chat/completions", ignoreCase = true)) base
                else "$base/chat/completions"
            }
            AiApiFormat.ANTHROPIC -> {
                if (base.endsWith("/messages", ignoreCase = true)) base
                else "$base/messages"
            }
            AiApiFormat.GEMINI -> {
                if (base.contains(":generateContent", ignoreCase = true)) {
                    base
                } else {
                    val cleanModel = config.model.trim().removePrefix("models/")
                    "$base/models/$cleanModel:generateContent"
                }
            }
        }
    }

    internal fun buildHeaders(config: AiConfig): Map<String, String> {
        val headers = linkedMapOf(
            "Content-Type" to "application/json; charset=UTF-8",
            "Accept" to "application/json",
        )
        val key = config.apiKey.trim()
        when (config.apiFormat) {
            AiApiFormat.OPENAI_COMPATIBLE -> {
                headers["Authorization"] = "Bearer $key"
                if (config.baseUrl.contains("openrouter.ai", ignoreCase = true)) {
                    headers["HTTP-Referer"] = "https://github.com/tiammue/Fossquiz"
                    headers["X-Title"] = "Fossquiz"
                }
            }
            AiApiFormat.ANTHROPIC -> {
                headers["x-api-key"] = key
                headers["anthropic-version"] = "2023-06-01"
            }
            AiApiFormat.GEMINI -> {
                headers["x-goog-api-key"] = key
            }
        }
        return headers
    }

    internal fun buildRequestBody(
        config: AiConfig,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
    ): String {
        return when (config.apiFormat) {
            AiApiFormat.OPENAI_COMPATIBLE -> buildJsonObject {
                put("model", config.model.trim())
                put(
                    "messages",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("role", "system")
                                put("content", systemPrompt)
                            },
                        )
                        add(
                            buildJsonObject {
                                put("role", "user")
                                put("content", userPrompt)
                            },
                        )
                    },
                )
            }.toString()

            AiApiFormat.ANTHROPIC -> buildJsonObject {
                put("model", config.model.trim())
                put("max_tokens", maxTokens)
                put("system", systemPrompt)
                put(
                    "messages",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("role", "user")
                                put("content", userPrompt)
                            },
                        )
                    },
                )
            }.toString()

            AiApiFormat.GEMINI -> buildJsonObject {
                put(
                    "system_instruction",
                    buildJsonObject {
                        put(
                            "parts",
                            buildJsonArray {
                                add(buildJsonObject { put("text", systemPrompt) })
                            },
                        )
                    },
                )
                put(
                    "contents",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("role", "user")
                                put(
                                    "parts",
                                    buildJsonArray {
                                        add(buildJsonObject { put("text", userPrompt) })
                                    },
                                )
                            },
                        )
                    },
                )
            }.toString()
        }
    }

    internal fun extractResponseText(format: AiApiFormat, rawBody: String): String {
        val root = try {
            json.parseToJsonElement(rawBody).jsonObject
        } catch (e: Exception) {
            throw IllegalStateException("Provider returned invalid JSON: ${rawBody.take(180)}")
        }

        val text = when (format) {
            AiApiFormat.OPENAI_COMPATIBLE -> {
                val choices = root["choices"] as? JsonArray
                val first = choices?.firstOrNull() as? JsonObject
                val message = first?.get("message") as? JsonObject
                val content = message?.get("content")
                extractContentElement(content)
            }
            AiApiFormat.ANTHROPIC -> {
                val content = root["content"] as? JsonArray
                content?.mapNotNull { part ->
                    val obj = part as? JsonObject ?: return@mapNotNull null
                    val type = obj["type"]?.jsonPrimitive?.contentOrNull
                    if (type == null || type == "text") {
                        obj["text"]?.jsonPrimitive?.contentOrNull
                    } else {
                        null
                    }
                }?.joinToString("")?.trim()
            }
            AiApiFormat.GEMINI -> {
                val candidates = root["candidates"] as? JsonArray
                val first = candidates?.firstOrNull() as? JsonObject
                val content = first?.get("content") as? JsonObject
                val parts = content?.get("parts") as? JsonArray
                parts?.mapNotNull { part ->
                    val obj = part as? JsonObject ?: return@mapNotNull null
                    val isThought = obj["thought"]?.jsonPrimitive?.booleanOrNull == true
                    if (isThought) null else obj["text"]?.jsonPrimitive?.contentOrNull
                }?.joinToString("")?.trim()
            }
        }

        if (text.isNullOrBlank()) {
            throw IllegalStateException("AI provider returned an empty response.")
        }
        return text
    }

    internal fun extractErrorMessage(code: Int, rawBody: String): String {
        val parsed = runCatching {
            val root = json.parseToJsonElement(rawBody) as? JsonObject
            val errObj = root?.get("error") as? JsonObject
            errObj?.get("message")?.jsonPrimitive?.contentOrNull
                ?: root?.get("message")?.jsonPrimitive?.contentOrNull
                ?: root?.get("detail")?.jsonPrimitive?.contentOrNull
        }.getOrNull()

        val hint = when (code) {
            401 -> "Check your API key in Settings."
            403 -> "Access denied. Check your API key and model permissions."
            404 -> "Endpoint or model not found. Verify the Base URL and Model name."
            429 -> "Rate limit or quota exceeded. Try again shortly."
            else -> null
        }

        return buildString {
            append("AI request failed (HTTP $code)")
            if (!parsed.isNullOrBlank()) {
                append(": ")
                append(parsed.trim().take(240))
            } else if (!hint.isNullOrBlank()) {
                append(": ")
                append(hint)
            }
        }
    }

    internal fun parseVocabResponse(
        raw: String,
        originalCards: List<AiVocabCardInput>,
        action: AiVocabAction,
    ): AiVocabResult {
        val jsonText = extractJsonPayload(raw)
        val element = try {
            json.parseToJsonElement(jsonText)
        } catch (e: Exception) {
            throw IllegalStateException("AI did not return valid JSON. Try again or use a different model.")
        }

        val rootObject = element as? JsonObject
        val cardsArray = when {
            element is JsonArray -> element
            rootObject != null -> rootObject["cards"] as? JsonArray
            else -> null
        } ?: throw IllegalStateException("AI response did not include a cards array.")

        val langAName = rootObject?.get("languageAName")?.jsonPrimitive?.contentOrNull?.trim()
            ?.takeIf { it.isNotBlank() }
        val langBName = rootObject?.get("languageBName")?.jsonPrimitive?.contentOrNull?.trim()
            ?.takeIf { it.isNotBlank() }

        val returnedById = LinkedHashMap<String, JsonObject>()
        val returnedByIndex = mutableListOf<JsonObject>()
        for (item in cardsArray) {
            val obj = item as? JsonObject ?: continue
            returnedByIndex.add(obj)
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim()
            if (!id.isNullOrBlank()) {
                returnedById[id] = obj
            }
        }

        val merged = originalCards.mapIndexed { index, original ->
            val obj = returnedById[original.id]
                ?: returnedByIndex.getOrNull(index)?.takeIf { returnedByIndex.size == originalCards.size }
                ?: return@mapIndexed original

            val newNotes = obj["notes"]?.jsonPrimitive?.contentOrNull?.trim() ?: original.notes

            if (action == AiVocabAction.ADD_LAUTSCHRIFT) {
                // Strictly preserve languageA and languageB when only adding Lautschrift
                original.copy(notes = newNotes)
            } else {
                val newA = obj["languageA"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: original.languageA
                val newB = obj["languageB"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: original.languageB
                original.copy(
                    languageA = newA,
                    languageB = newB,
                    notes = newNotes,
                )
            }
        }

        return AiVocabResult(
            languageAName = if (action == AiVocabAction.ADD_LAUTSCHRIFT) null else langAName,
            languageBName = if (action == AiVocabAction.ADD_LAUTSCHRIFT) null else langBName,
            cards = merged,
        )
    }

    internal fun extractJsonPayload(raw: String): String {
        val trimmed = raw.trim()
        val fenced = Regex("""```(?:json)?\s*([\s\S]*?)```""", RegexOption.IGNORE_CASE).find(trimmed)
        val candidate = fenced?.groupValues?.getOrNull(1)?.trim() ?: trimmed

        val firstObj = candidate.indexOf('{')
        val firstArr = candidate.indexOf('[')
        val start = when {
            firstObj < 0 -> firstArr
            firstArr < 0 -> firstObj
            else -> minOf(firstObj, firstArr)
        }
        if (start < 0) return candidate

        val openChar = candidate[start]
        val closeChar = if (openChar == '{') '}' else ']'
        val end = candidate.lastIndexOf(closeChar)
        return if (end > start) candidate.substring(start, end + 1) else candidate
    }

    private fun sendCompletion(
        config: AiConfig,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
    ): String {
        val url = resolveEndpointUrl(config)
        val headers = buildHeaders(config)
        val body = buildRequestBody(config, systemPrompt, userPrompt, maxTokens)
        val response = transport.post(url, headers, body)
        if (response.code !in 200..299) {
            throw IOException(extractErrorMessage(response.code, response.body))
        }
        return extractResponseText(config.apiFormat, response.body)
    }

    private fun extractContentElement(element: JsonElement?): String? {
        return when (element) {
            is JsonPrimitive -> element.contentOrNull
            is JsonArray -> element.mapNotNull { item ->
                val obj = item as? JsonObject ?: return@mapNotNull null
                obj["text"]?.jsonPrimitive?.contentOrNull
            }.joinToString("")
            else -> null
        }?.trim()
    }

    private fun buildSystemPrompt(
        action: AiVocabAction,
        lautschriftTarget: LautschriftTarget,
    ): String {
        val lautschriftRule = when (lautschriftTarget) {
            LautschriftTarget.LANGUAGE_A ->
                "Add accurate IPA phonetic transcription (Lautschrift) enclosed in slashes /.../ for the Language A word or phrase."
            LautschriftTarget.LANGUAGE_B ->
                "Add accurate IPA phonetic transcription (Lautschrift) enclosed in slashes /.../ for the Language B word or phrase."
            LautschriftTarget.BOTH ->
                "Add accurate IPA phonetic transcription (Lautschrift) enclosed in slashes /.../ for both Language A and Language B."
        }

        return when (action) {
            AiVocabAction.FIX_ALL -> """
You are a meticulous language teacher and vocabulary editor.
Your job is to verify and fix vocabulary flashcards so every entry is accurate, natural, and free of errors.

Rules:
- Fix spelling mistakes, typos, missing accents/diacritics (e.g. Spanish accents, German umlauts, French accents), capitalization (e.g. capitalize German nouns), articles/genders, and inaccurate or unnatural translations.
- Fix any mistakes in existing notes, and keep useful existing notes intact.
- Keep the exact same cards in the exact same order with the exact same "id" values. Do not drop, merge, or invent cards.
- If a card is already correct, return it unchanged.
- Return ONLY a valid JSON object matching the requested schema. No markdown fences, no commentary.
""".trimIndent()

            AiVocabAction.ADD_LAUTSCHRIFT -> """
You are a phonetics and language expert adding IPA phonetic transcriptions (Lautschrift) to vocabulary flashcards.

Rules:
- $lautschriftRule
- Put the Lautschrift into each card's "notes" field.
- Preserve existing notes! If a card already has notes, format it cleanly as "/.../ · <existing notes>" (or update the existing Lautschrift in place if one is already present, without duplicating it). If notes is empty, set notes to just "/.../".
- Do NOT change "languageA" or "languageB" text — keep them identical to the input.
- Keep the exact same cards in the exact same order with the exact same "id" values.
- Return ONLY a valid JSON object matching the requested schema. No markdown fences, no commentary.
""".trimIndent()

            AiVocabAction.FIX_AND_LAUTSCHRIFT -> """
You are a meticulous language teacher and phonetics expert.
Your job is to verify and fix vocabulary flashcards AND add accurate IPA phonetic transcription (Lautschrift) to the notes.

Rules:
- Fix spelling mistakes, typos, missing accents/diacritics, capitalization, articles/genders, and inaccurate or unnatural translations.
- $lautschriftRule
- Put the Lautschrift into each card's "notes" field while preserving and correcting any existing notes (format as "/.../ · <existing notes>" when other notes exist, without duplicating existing Lautschrift).
- Keep the exact same cards in the exact same order with the exact same "id" values. Do not drop, merge, or invent cards.
- Return ONLY a valid JSON object matching the requested schema. No markdown fences, no commentary.
""".trimIndent()
        }
    }

    private fun buildUserPrompt(
        action: AiVocabAction,
        lautschriftTarget: LautschriftTarget,
        title: String,
        languageAName: String,
        languageBName: String,
        cards: List<AiVocabCardInput>,
        inferLanguageNames: Boolean,
    ): String {
        val payload = buildJsonObject {
            put("title", title)
            put("languageAName", languageAName)
            put("languageBName", languageBName)
            put(
                "cards",
                buildJsonArray {
                    for (card in cards) {
                        add(
                            buildJsonObject {
                                put("id", card.id)
                                put("languageA", card.languageA)
                                put("languageB", card.languageB)
                                put("notes", card.notes)
                            },
                        )
                    }
                },
            )
        }.toString()

        val taskLine = when (action) {
            AiVocabAction.FIX_ALL ->
                "Check and fix all cards below so every word, translation, and note is completely correct."
            AiVocabAction.ADD_LAUTSCHRIFT -> {
                val targetDesc = when (lautschriftTarget) {
                    LautschriftTarget.LANGUAGE_A -> languageAName
                    LautschriftTarget.LANGUAGE_B -> languageBName
                    LautschriftTarget.BOTH -> "$languageAName and $languageBName"
                }
                "Add IPA phonetic transcription (Lautschrift) for $targetDesc to the notes field of each card below."
            }
            AiVocabAction.FIX_AND_LAUTSCHRIFT -> {
                val targetDesc = when (lautschriftTarget) {
                    LautschriftTarget.LANGUAGE_A -> languageAName
                    LautschriftTarget.LANGUAGE_B -> languageBName
                    LautschriftTarget.BOTH -> "$languageAName and $languageBName"
                }
                "Fix any errors in all cards below AND add IPA phonetic transcription (Lautschrift) for $targetDesc to each card's notes."
            }
        }

        val langNameNote = if (inferLanguageNames) {
            "\nAlso infer the actual language names for \"languageAName\" and \"languageBName\" if they are currently generic placeholders."
        } else {
            ""
        }

        return """
$taskLine$langNameNote

Return ONLY JSON with this exact shape:
{
  "languageAName": "$languageAName",
  "languageBName": "$languageBName",
  "cards": [
    {"id": "...", "languageA": "...", "languageB": "...", "notes": "..."}
  ]
}

Input:
$payload
""".trimIndent()
    }

    private fun isGenericLanguageName(name: String): Boolean {
        val normalized = name.trim().lowercase()
        return normalized.isEmpty() ||
            normalized == "language a" ||
            normalized == "language b" ||
            normalized == "side a" ||
            normalized == "side b"
    }

    companion object {
        private const val BATCH_SIZE = 25

        private object UrlConnectionTransport : HttpTransport {
            override fun post(url: String, headers: Map<String, String>, body: String): HttpResponse {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = 120_000
                    doOutput = true
                    instanceFollowRedirects = true
                    for ((k, v) in headers) {
                        setRequestProperty(k, v)
                    }
                }
                return try {
                    connection.outputStream.use { out ->
                        out.write(body.toByteArray(Charsets.UTF_8))
                    }
                    val code = connection.responseCode
                    val stream = if (code in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream ?: connection.inputStream
                    }
                    val responseBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    HttpResponse(code, responseBody)
                } finally {
                    connection.disconnect()
                }
            }
        }
    }
}
