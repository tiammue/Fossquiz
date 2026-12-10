package com.fossquiz.app.server

import android.content.res.AssetManager
import com.fossquiz.app.BuildConfig
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.ImportedSet
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.StudySessionEntity
import com.fossquiz.app.data.StudySetEntity
import com.fossquiz.app.data.VocabCard
import com.fossquiz.app.data.VocabJson
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID

class FossquizHttpServer(
    port: Int,
    private val repository: StudyRepository,
    private val assetManager: AssetManager,
) : NanoHTTPD("0.0.0.0", port) {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri.trimEnd('/').ifEmpty { "/" }
        val method = session.method

        if (method == Method.OPTIONS) {
            return corsResponse(newFixedLengthResponse(Response.Status.OK, "text/plain", ""))
        }

        return try {
            when {
                // Static assets
                method == Method.GET && (uri == "/" || uri == "/index.html") ->
                    serveAsset("web/index.html", "text/html; charset=UTF-8")
                method == Method.GET && uri == "/style.css" ->
                    serveAsset("web/style.css", "text/css; charset=UTF-8")
                method == Method.GET && uri == "/app.js" ->
                    serveAsset("web/app.js", "application/javascript; charset=UTF-8")
                method == Method.GET && uri == "/favicon.ico" ->
                    corsResponse(newFixedLengthResponse(Response.Status.NO_CONTENT, "image/x-icon", ""))

                // API Status & Prompt
                method == Method.GET && uri == "/api/status" ->
                    jsonResponse(
                        Response.Status.OK,
                        buildJsonObject {
                            put("status", "ok")
                            put("app", "Fossquiz")
                            put("version", BuildConfig.VERSION_NAME)
                        }.toString(),
                    )
                method == Method.GET && uri == "/api/prompt" ->
                    jsonResponse(
                        Response.Status.OK,
                        buildJsonObject {
                            put("prompt", VocabJson.LLM_PROMPT)
                        }.toString(),
                    )

                // Difficult words & card result endpoints
                method == Method.GET && uri == "/api/difficult" -> handleGetDifficult(session)
                method == Method.POST && uri == "/api/card-result" -> handleRecordCardResult(session)

                // History endpoints
                method == Method.GET && uri == "/api/history" -> handleGetHistory(session)
                method == Method.POST && uri == "/api/history" -> handleCreateHistory(session)
                method == Method.DELETE && uri == "/api/history" -> handleClearHistory()
                method == Method.DELETE && uri.startsWith("/api/history/") ->
                    handleDeleteHistoryItem(uri.removePrefix("/api/history/"))

                // Sets collection
                method == Method.GET && uri == "/api/sets" -> handleGetSets()
                method == Method.POST && uri == "/api/import" -> handleImport(session)
                method == Method.POST && uri == "/api/sets" -> handleCreateSet(session)

                // Single set operations
                uri.startsWith("/api/sets/") -> handleSingleSet(uri.removePrefix("/api/sets/"), method, session)

                else -> jsonResponse(Response.Status.NOT_FOUND, """{"error":"Endpoint not found"}""")
            }
        } catch (e: Exception) {
            jsonResponse(
                Response.Status.INTERNAL_ERROR,
                buildJsonObject {
                    put("error", e.message ?: "Internal server error")
                }.toString(),
            )
        }
    }

    private fun handleGetDifficult(session: IHTTPSession): Response {
        val setId = session.parameters["setId"]?.firstOrNull()?.takeIf { it.isNotBlank() }
        val items = runBlocking {
            repository.getDifficultCards(setId?.let { setOf(it) })
        }
        val json = buildJsonArray {
            for (item in items) {
                add(
                    buildJsonObject {
                        put("cardId", item.card.id)
                        put("setId", item.card.setId)
                        put("setTitle", item.setTitle)
                        put("languageA", item.card.languageA)
                        put("languageB", item.card.languageB)
                        put("notes", item.card.notes)
                        put("failCount", item.stat.failCount)
                        put("successCount", item.stat.successCount)
                        put("consecutiveCorrect", item.stat.consecutiveCorrect)
                    },
                )
            }
        }.toString()
        return jsonResponse(Response.Status.OK, json)
    }

    private fun handleRecordCardResult(session: IHTTPSession): Response {
        val body = extractBody(session)
        val root = try {
            jsonParser.parseToJsonElement(body).jsonObject
        } catch (_: Exception) {
            return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"Invalid JSON"}""")
        }
        val cardId = root["cardId"]?.jsonPrimitive?.content?.trim().orEmpty()
        val setId = root["setId"]?.jsonPrimitive?.content?.trim().orEmpty()
        val correct = root["correct"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()
            ?: return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"Missing correct flag"}""")
        if (cardId.isBlank() || setId.isBlank()) {
            return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"Missing cardId or setId"}""")
        }
        val stat = runBlocking { repository.recordCardResult(cardId, setId, correct) }
        return jsonResponse(
            Response.Status.OK,
            buildJsonObject {
                put("cardId", stat.cardId)
                put("isDifficult", stat.isDifficult)
                put("failCount", stat.failCount)
                put("consecutiveCorrect", stat.consecutiveCorrect)
            }.toString(),
        )
    }

    private fun handleGetHistory(session: IHTTPSession): Response {
        val setId = session.parameters["setId"]?.firstOrNull()
        val list = runBlocking { repository.getAllSessions() }
            .filter { setId.isNullOrBlank() || it.setId == setId }
        val json = buildJsonArray {
            for (item in list) {
                add(
                    buildJsonObject {
                        put("id", item.id)
                        put("setId", item.setId)
                        put("setTitle", item.setTitle)
                        put("mode", item.mode)
                        put("correctCount", item.correctCount)
                        put("totalCount", item.totalCount)
                        put("scorePercent", item.scorePercent)
                        put("timestamp", item.timestamp)
                        put("durationSeconds", item.durationSeconds)
                    },
                )
            }
        }.toString()
        return jsonResponse(Response.Status.OK, json)
    }

    private fun handleCreateHistory(session: IHTTPSession): Response {
        val body = extractBody(session)
        val root = try {
            jsonParser.parseToJsonElement(body).jsonObject
        } catch (_: Exception) {
            return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"Invalid JSON"}""")
        }

        val id = root["id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString()
        val setId = root["setId"]?.jsonPrimitive?.content ?: ""
        val setTitle = root["setTitle"]?.jsonPrimitive?.content ?: "Vocabulary Set"
        val mode = root["mode"]?.jsonPrimitive?.content ?: "quiz"
        val correct = root["correctCount"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
        val total = root["totalCount"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
        val score = if (total > 0) (correct * 100) / total else 0
        val timestamp = root["timestamp"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()
        val duration = root["durationSeconds"]?.jsonPrimitive?.longOrNull ?: 0L

        val entity = StudySessionEntity(
            id = id,
            setId = setId,
            setTitle = setTitle,
            mode = mode,
            correctCount = correct,
            totalCount = total,
            scorePercent = score,
            timestamp = timestamp,
            durationSeconds = duration,
        )
        runBlocking { repository.logSession(entity) }
        return jsonResponse(
            Response.Status.OK,
            buildJsonObject {
                put("status", "logged")
                put("id", id)
            }.toString(),
        )
    }

    private fun handleDeleteHistoryItem(id: String): Response {
        runBlocking { repository.deleteSession(id) }
        return jsonResponse(Response.Status.OK, """{"status":"deleted"}""")
    }

    private fun handleClearHistory(): Response {
        runBlocking { repository.clearHistory() }
        return jsonResponse(Response.Status.OK, """{"status":"cleared"}""")
    }

    private fun handleGetSets(): Response {
        val library = runBlocking { repository.getAllSets() }
        val json = buildJsonArray {
            for (item in library) {
                add(
                    buildJsonObject {
                        put("id", item.set.id)
                        put("title", item.set.title)
                        put("description", item.set.description)
                        put("languageAName", item.set.languageAName.ifBlank { "Language A" })
                        put("languageBName", item.set.languageBName.ifBlank { "Language B" })
                        put("createdAt", item.set.createdAt)
                        put("updatedAt", item.set.updatedAt)
                        put("bestMatchMillis", item.set.bestMatchMillis)
                        put("cardCount", item.cards.size)
                    },
                )
            }
        }.toString()
        return jsonResponse(Response.Status.OK, json)
    }

    private fun handleSingleSet(subPath: String, method: Method, session: IHTTPSession): Response {
        val segments = subPath.split('/')
        val setId = segments[0]

        if (segments.size == 1) {
            return when (method) {
                Method.GET -> handleGetSet(setId)
                Method.PUT -> handleUpdateSet(setId, session)
                Method.DELETE -> handleDeleteSet(setId)
                else -> jsonResponse(Response.Status.METHOD_NOT_ALLOWED, """{"error":"Method not allowed"}""")
            }
        }

        if (segments.size == 2 && segments[1] == "export" && method == Method.GET) {
            return handleExportSet(setId)
        }

        if (segments.size == 2 && segments[1] == "match-best" && method == Method.POST) {
            return handleUpdateBestMatch(setId, session)
        }

        if (segments.size == 4 && segments[1] == "cards" && segments[3] == "star" && method == Method.POST) {
            val cardId = segments[2]
            return handleToggleCardStar(setId, cardId)
        }

        return jsonResponse(Response.Status.NOT_FOUND, """{"error":"Resource not found"}""")
    }

    private fun handleGetSet(setId: String): Response {
        val set = runBlocking { repository.getSet(setId) }
            ?: return jsonResponse(Response.Status.NOT_FOUND, """{"error":"Set not found"}""")
        val cards = runBlocking { repository.getCards(setId) }

        val json = buildJsonObject {
            put("id", set.id)
            put("title", set.title)
            put("description", set.description)
            put("languageAName", set.languageAName.ifBlank { "Language A" })
            put("languageBName", set.languageBName.ifBlank { "Language B" })
            put("createdAt", set.createdAt)
            put("updatedAt", set.updatedAt)
            put("bestMatchMillis", set.bestMatchMillis)
            put(
                "cards",
                buildJsonArray {
                    for (card in cards) {
                        add(
                            buildJsonObject {
                                put("id", card.id)
                                put("setId", card.setId)
                                put("languageA", card.languageA)
                                put("languageB", card.languageB)
                                put("notes", card.notes)
                                put("position", card.position)
                                put("starred", card.starred)
                            },
                        )
                    }
                },
            )
        }.toString()

        return jsonResponse(Response.Status.OK, json)
    }

    private fun handleImport(session: IHTTPSession): Response {
        val body = extractBody(session)
        if (body.isBlank()) {
            return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"No JSON content provided"}""")
        }

        val fallbackTitle = session.parameters["title"]?.firstOrNull()?.trim().orEmpty().ifBlank { "Web import" }
        val parsed = try {
            VocabJson.parse(body, fallbackTitle)
        } catch (e: Exception) {
            return jsonResponse(
                Response.Status.BAD_REQUEST,
                buildJsonObject {
                    put("error", e.message ?: "Failed to parse JSON")
                }.toString(),
            )
        }

        val ids = runBlocking { repository.importAll(parsed) }
        val totalCards = parsed.sumOf { it.cards.size }

        return jsonResponse(
            Response.Status.OK,
            buildJsonObject {
                put("success", true)
                put("importedCount", parsed.size)
                put("cardCount", totalCards)
                put(
                    "setIds",
                    buildJsonArray {
                        for (id in ids) add(JsonPrimitive(id))
                    },
                )
            }.toString(),
        )
    }

    private fun handleCreateSet(session: IHTTPSession): Response {
        val body = extractBody(session)
        if (body.isBlank()) {
            return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"No JSON content provided"}""")
        }
        val obj = try {
            jsonParser.parseToJsonElement(body).jsonObject
        } catch (e: Exception) {
            return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"Invalid JSON"}""")
        }

        val title = obj["title"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "New Set" }
        val description = obj["description"]?.jsonPrimitive?.content?.trim().orEmpty()
        val langA = obj["languageAName"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "Language A" }
        val langB = obj["languageBName"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "Language B" }

        val cardsElement = obj["cards"] as? JsonArray ?: JsonArray(emptyList())
        val vocabCards = cardsElement.mapNotNull { element ->
            val cardObj = element as? JsonObject ?: return@mapNotNull null
            val a = cardObj["languageA"]?.jsonPrimitive?.content?.trim().orEmpty()
            val b = cardObj["languageB"]?.jsonPrimitive?.content?.trim().orEmpty()
            val notes = cardObj["notes"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (a.isNotBlank() && b.isNotBlank()) VocabCard(a, b, notes) else null
        }

        val imported = ImportedSet(
            title = title,
            description = description,
            languageAName = langA,
            languageBName = langB,
            cards = vocabCards,
        )

        val ids = runBlocking { repository.importAll(listOf(imported)) }
        val newId = ids.firstOrNull() ?: UUID.randomUUID().toString()

        return jsonResponse(
            Response.Status.OK,
            buildJsonObject {
                put("success", true)
                put("id", newId)
            }.toString(),
        )
    }

    private fun handleUpdateSet(setId: String, session: IHTTPSession): Response {
        val body = extractBody(session)
        val obj = try {
            jsonParser.parseToJsonElement(body).jsonObject
        } catch (e: Exception) {
            return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"Invalid JSON"}""")
        }

        val existing = runBlocking { repository.getSet(setId) }
            ?: return jsonResponse(Response.Status.NOT_FOUND, """{"error":"Set not found"}""")

        val title = obj["title"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { existing.title }
        val description = obj["description"]?.jsonPrimitive?.content?.trim() ?: existing.description
        val langA = obj["languageAName"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { existing.languageAName }
        val langB = obj["languageBName"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { existing.languageBName }

        val cardsArray = obj["cards"] as? JsonArray
        val now = System.currentTimeMillis()

        val updatedSet = existing.copy(
            title = title,
            description = description,
            languageAName = langA,
            languageBName = langB,
            updatedAt = now,
        )

        val newCards = cardsArray?.mapIndexedNotNull { index, element ->
            val cardObj = element as? JsonObject ?: return@mapIndexedNotNull null
            val cardId = cardObj["id"]?.jsonPrimitive?.content?.takeUnless { it.startsWith("temp-") }
                ?: UUID.randomUUID().toString()
            val a = cardObj["languageA"]?.jsonPrimitive?.content?.trim().orEmpty()
            val b = cardObj["languageB"]?.jsonPrimitive?.content?.trim().orEmpty()
            val notes = cardObj["notes"]?.jsonPrimitive?.content?.trim().orEmpty()
            val starred = cardObj["starred"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false

            if (a.isNotBlank() && b.isNotBlank()) {
                CardEntity(
                    id = cardId,
                    setId = setId,
                    languageA = a,
                    languageB = b,
                    notes = notes,
                    position = index,
                    starred = starred,
                )
            } else null
        }

        runBlocking {
            if (newCards != null) {
                repository.save(updatedSet, newCards)
            } else {
                val currentCards = repository.getCards(setId)
                repository.save(updatedSet, currentCards)
            }
        }

        return jsonResponse(
            Response.Status.OK,
            buildJsonObject {
                put("success", true)
                put("id", setId)
            }.toString(),
        )
    }

    private fun handleDeleteSet(setId: String): Response {
        runBlocking { repository.deleteSet(setId) }
        return jsonResponse(Response.Status.OK, """{"success":true}""")
    }

    private fun handleToggleCardStar(setId: String, cardId: String): Response {
        val cards = runBlocking { repository.getCards(setId) }
        val card = cards.firstOrNull { it.id == cardId }
            ?: return jsonResponse(Response.Status.NOT_FOUND, """{"error":"Card not found"}""")

        val updated = card.copy(starred = !card.starred)
        runBlocking { repository.updateCard(updated) }

        return jsonResponse(
            Response.Status.OK,
            buildJsonObject {
                put("id", card.id)
                put("starred", updated.starred)
            }.toString(),
        )
    }

    private fun handleUpdateBestMatch(setId: String, session: IHTTPSession): Response {
        val body = extractBody(session)
        val millis = try {
            jsonParser.parseToJsonElement(body).jsonObject["millis"]?.jsonPrimitive?.longOrNull ?: 0L
        } catch (_: Exception) { 0L }

        if (millis > 0) {
            runBlocking { repository.setBestMatch(setId, millis) }
        }
        return jsonResponse(
            Response.Status.OK,
            buildJsonObject {
                put("success", true)
                put("bestMatchMillis", millis)
            }.toString(),
        )
    }

    private fun handleExportSet(setId: String): Response {
        val set = runBlocking { repository.getSet(setId) }
            ?: return jsonResponse(Response.Status.NOT_FOUND, """{"error":"Set not found"}""")
        val cards = runBlocking { repository.getCards(setId) }
        val json = VocabJson.export(
            title = set.title,
            description = set.description,
            cards = cards.map { VocabCard(it.languageA, it.languageB, it.notes) },
            languageAName = set.languageAName,
            languageBName = set.languageBName,
        )
        val safeName = set.title.replace(Regex("[^a-zA-Z0-9.-]"), "_").take(50).ifBlank { "vocabulary" }
        val response = newFixedLengthResponse(Response.Status.OK, "application/json; charset=UTF-8", json)
        response.addHeader("Content-Disposition", "attachment; filename=\"$safeName.json\"")
        return corsResponse(response)
    }

    private fun serveAsset(assetPath: String, mimeType: String): Response {
        return try {
            val bytes = assetManager.open(assetPath).use { it.readBytes() }
            val response = newFixedLengthResponse(
                Response.Status.OK,
                mimeType,
                ByteArrayInputStream(bytes),
                bytes.size.toLong(),
            )
            corsResponse(response)
        } catch (e: Exception) {
            jsonResponse(Response.Status.NOT_FOUND, """{"error":"File not found"}""")
        }
    }

    private fun extractBody(session: IHTTPSession): String {
        return try {
            val length = session.headers["content-length"]?.toIntOrNull() ?: 0
            if (length > 0) {
                val buffer = ByteArray(length)
                var totalRead = 0
                while (totalRead < length) {
                    val read = session.inputStream.read(buffer, totalRead, length - totalRead)
                    if (read == -1) break
                    totalRead += read
                }
                String(buffer, 0, totalRead, Charsets.UTF_8)
            } else {
                val files = HashMap<String, String>()
                session.parseBody(files)
                files["postData"] ?: ""
            }
        } catch (_: Exception) {
            val files = HashMap<String, String>()
            try {
                session.parseBody(files)
                files["postData"] ?: ""
            } catch (_: Exception) { "" }
        }
    }

    private fun jsonResponse(status: Response.Status, json: String): Response {
        return corsResponse(newFixedLengthResponse(status, "application/json; charset=UTF-8", json))
    }

    private fun corsResponse(response: Response): Response {
        response.addHeader("Access-Control-Allow-Origin", "*")
        response.addHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
        response.addHeader("Access-Control-Allow-Headers", "Content-Type, Authorization, Accept")
        return response
    }
}
