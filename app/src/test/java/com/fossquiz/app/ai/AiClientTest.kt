package com.fossquiz.app.ai

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiClientTest {
    private val client = AiClient()

    @Test
    fun resolvesEndpointsForAllProviderFormats() {
        val openai = AiConfig(
            providerId = AiProviderPreset.OPENAI.id,
            apiKey = "sk-test",
            baseUrl = "https://api.openai.com/v1/",
            model = "gpt-4o-mini",
            apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
        )
        assertEquals("https://api.openai.com/v1/chat/completions", client.resolveEndpointUrl(openai))

        val alreadyFullOpenAi = openai.copy(baseUrl = "https://my-proxy.example/v1/chat/completions")
        assertEquals("https://my-proxy.example/v1/chat/completions", client.resolveEndpointUrl(alreadyFullOpenAi))

        val anthropic = AiConfig(
            providerId = AiProviderPreset.ANTHROPIC.id,
            apiKey = "sk-ant-test",
            baseUrl = "https://api.anthropic.com/v1",
            model = "claude-haiku-4-5",
            apiFormat = AiApiFormat.ANTHROPIC,
        )
        assertEquals("https://api.anthropic.com/v1/messages", client.resolveEndpointUrl(anthropic))

        val gemini = AiConfig(
            providerId = AiProviderPreset.GEMINI.id,
            apiKey = "AIza-test",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/",
            model = "gemini-2.5-flash",
            apiFormat = AiApiFormat.GEMINI,
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
            client.resolveEndpointUrl(gemini),
        )
    }

    @Test
    fun buildsAuthHeadersPerFormat() {
        val openRouterHeaders = client.buildHeaders(
            AiConfig(
                providerId = AiProviderPreset.OPENROUTER.id,
                apiKey = "sk-or-123",
                baseUrl = AiProviderPreset.OPENROUTER.defaultBaseUrl,
                model = "openai/gpt-4o-mini",
                apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
            ),
        )
        assertEquals("Bearer sk-or-123", openRouterHeaders["Authorization"])
        assertEquals("Fossquiz", openRouterHeaders["X-Title"])

        val anthropicHeaders = client.buildHeaders(
            AiConfig(
                providerId = AiProviderPreset.ANTHROPIC.id,
                apiKey = "sk-ant-123",
                baseUrl = AiProviderPreset.ANTHROPIC.defaultBaseUrl,
                model = "claude-haiku-4-5",
                apiFormat = AiApiFormat.ANTHROPIC,
            ),
        )
        assertEquals("sk-ant-123", anthropicHeaders["x-api-key"])
        assertEquals("2023-06-01", anthropicHeaders["anthropic-version"])

        val geminiHeaders = client.buildHeaders(
            AiConfig(
                providerId = AiProviderPreset.GEMINI.id,
                apiKey = "AIza-123",
                baseUrl = AiProviderPreset.GEMINI.defaultBaseUrl,
                model = "gemini-2.5-flash",
                apiFormat = AiApiFormat.GEMINI,
            ),
        )
        assertEquals("AIza-123", geminiHeaders["x-goog-api-key"])
    }

    @Test
    fun extractsTextFromAllProviderResponseShapes() {
        val openaiBody = """
            {"choices":[{"message":{"role":"assistant","content":"{\"cards\":[]}"}}]}
        """.trimIndent()
        assertEquals("{\"cards\":[]}", client.extractResponseText(AiApiFormat.OPENAI_COMPATIBLE, openaiBody))

        val anthropicBody = """
            {"content":[{"type":"text","text":"Hello "},{"type":"text","text":"world"}]}
        """.trimIndent()
        assertEquals("Hello world", client.extractResponseText(AiApiFormat.ANTHROPIC, anthropicBody))

        val geminiThinkingBody = """
            {
              "candidates":[
                {
                  "content":{
                    "parts":[
                      {"thought":true,"text":"internal reasoning"},
                      {"text":"{\"cards\":[]}"}
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals("{\"cards\":[]}", client.extractResponseText(AiApiFormat.GEMINI, geminiThinkingBody))
    }

    @Test
    fun parseVocabFixAllExtractsFencedJsonAndFixesFields() {
        val original = listOf(
            AiVocabCardInput("c1", "la estacion", "the station", "fem."),
            AiVocabCardInput("c2", "el arbol", "tree", ""),
        )
        val raw = """
            Here is the corrected list:
            ```json
            {
              "languageAName": "Spanish",
              "languageBName": "English",
              "cards": [
                {"id": "c1", "languageA": "la estación", "languageB": "station", "notes": "feminine"},
                {"id": "c2", "languageA": "el árbol", "languageB": "tree", "notes": "masculine"}
              ]
            }
            ```
        """.trimIndent()

        val result = client.parseVocabResponse(raw, original, AiVocabAction.FIX_ALL)
        assertEquals("Spanish", result.languageAName)
        assertEquals("English", result.languageBName)
        assertEquals(2, result.cards.size)
        assertEquals("la estación", result.cards[0].languageA)
        assertEquals("feminine", result.cards[0].notes)
        assertEquals("el árbol", result.cards[1].languageA)
    }

    @Test
    fun parseVocabLautschriftStrictlyPreservesWords() {
        val original = listOf(
            AiVocabCardInput("c1", "la estación", "station", "feminine"),
        )
        val raw = """
            {
              "languageAName": "Spanish",
              "languageBName": "English",
              "cards": [
                {
                  "id": "c1",
                  "languageA": "SHOULD NOT OVERWRITE",
                  "languageB": "SHOULD NOT OVERWRITE",
                  "notes": "/la estaˈθjon/ · feminine"
                }
              ]
            }
        """.trimIndent()

        val result = client.parseVocabResponse(raw, original, AiVocabAction.ADD_LAUTSCHRIFT)
        assertNull(result.languageAName)
        assertNull(result.languageBName)
        assertEquals("la estación", result.cards[0].languageA)
        assertEquals("station", result.cards[0].languageB)
        assertEquals("/la estaˈθjon/ · feminine", result.cards[0].notes)
    }

    @Test
    fun processVocabularyWorksEndToEndWithMockTransport() = runBlocking {
        val fakeClient = AiClient { url, headers, _ ->
            assertEquals("https://api.openai.com/v1/chat/completions", url)
            assertEquals("Bearer sk-demo", headers["Authorization"])
            AiClient.HttpResponse(
                code = 200,
                body = """
                    {
                      "choices": [
                        {
                          "message": {
                            "content": "{\"cards\":[{\"id\":\"1\",\"languageA\":\"hola\",\"languageB\":\"hello\",\"notes\":\"/ˈola/\"}]}"
                          }
                        }
                      ]
                    }
                """.trimIndent(),
            )
        }

        val config = AiConfig(
            providerId = AiProviderPreset.OPENAI.id,
            apiKey = "sk-demo",
            baseUrl = AiProviderPreset.OPENAI.defaultBaseUrl,
            model = "gpt-4o-mini",
            apiFormat = AiApiFormat.OPENAI_COMPATIBLE,
        )
        val res = fakeClient.processVocabulary(
            config = config,
            action = AiVocabAction.ADD_LAUTSCHRIFT,
            lautschriftTarget = LautschriftTarget.LANGUAGE_A,
            title = "Greetings",
            languageAName = "Spanish",
            languageBName = "English",
            cards = listOf(AiVocabCardInput("1", "hola", "hello", "")),
        )
        assertTrue(res.isSuccess)
        val vocab = res.getOrThrow()
        assertEquals("/ˈola/", vocab.cards.single().notes)
        assertEquals("hola", vocab.cards.single().languageA)
    }

    @Test
    fun extractsReadableErrorMessages() {
        val msg = client.extractErrorMessage(401, """{"error":{"message":"Incorrect API key provided"}}""")
        assertEquals("AI request failed (HTTP 401): Incorrect API key provided", msg)
    }
}
