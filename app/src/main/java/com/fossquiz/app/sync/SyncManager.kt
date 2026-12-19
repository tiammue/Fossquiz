package com.fossquiz.app.sync

import android.content.Context
import android.os.Build
import androidx.room.withTransaction
import com.fossquiz.app.data.AppDatabase
import com.fossquiz.app.data.AppSettings
import com.fossquiz.app.data.CardStatEntity
import com.fossquiz.app.widget.StreakWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class SyncManager(
    private val appContext: Context,
    private val db: AppDatabase,
    private val appSettings: AppSettings,
    private val settingsManager: SyncSettingsManager,
    private val transport: SyncHttpTransport = UrlConnectionSyncTransport,
) {
    interface SyncHttpTransport {
        fun request(
            method: String,
            url: String,
            headers: Map<String, String>,
            body: String? = null,
        ): HttpResult
    }

    data class HttpResult(
        val code: Int,
        val body: String,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val syncMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var debounceJob: Job? = null
    @Volatile
    private var lastAttemptedAt: Long = 0L

    private val _uiState = MutableStateFlow(
        SyncUiState(lastSuccessAt = settingsManager.currentConfig().lastServerSyncAt),
    )
    val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

    fun scheduleAutoSync(delayMs: Long = 1500L) {
        val cfg = settingsManager.currentConfig()
        if (!cfg.isConfigured || !cfg.autoSyncEnabled) return
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(delayMs)
            syncNow(forceFull = false)
        }
    }

    fun scheduleResumeSync(minIntervalMs: Long = 15_000L) {
        val cfg = settingsManager.currentConfig()
        if (!cfg.isConfigured || !cfg.autoSyncEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastAttemptedAt < minIntervalMs) return
        scheduleAutoSync(delayMs = 300L)
    }

    fun pairAndSyncAsync(serverUrl: String, syncToken: String) {
        settingsManager.saveConnection(
            serverUrl = serverUrl,
            syncToken = syncToken,
            autoSyncEnabled = settingsManager.currentConfig().autoSyncEnabled,
        )
        scope.launch {
            syncNow(forceFull = true)
        }
    }

    suspend fun loginWithPassword(rawServerUrl: String, password: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val baseUrl = SyncSettingsManager.normalizeServerUrl(rawServerUrl)
                if (baseUrl.isBlank()) throw IllegalArgumentException("Enter a server URL first.")
                if (password.isBlank()) throw IllegalArgumentException("Enter your server password.")

                val payload = buildJsonObject { put("password", password) }.toString()
                val res = transport.request(
                    method = "POST",
                    url = "$baseUrl/api/auth/login",
                    headers = mapOf(
                        "Content-Type" to "application/json; charset=UTF-8",
                        "Accept" to "application/json",
                    ),
                    body = payload,
                )
                if (res.code !in 200..299) {
                    throw IOException(extractError(res.code, res.body))
                }
                val root = json.parseToJsonElement(res.body) as? JsonObject
                val syncToken = root?.get("syncToken")?.jsonPrimitive?.contentOrNull?.trim()
                    ?: root?.get("token")?.jsonPrimitive?.contentOrNull?.trim()
                if (syncToken.isNullOrBlank()) {
                    throw IOException("Server did not return a sync token.")
                }
                Result.success(syncToken)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun testConnection(rawServerUrl: String, syncToken: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val baseUrl = SyncSettingsManager.normalizeServerUrl(rawServerUrl)
                if (baseUrl.isBlank()) throw IllegalArgumentException("Enter a server URL first.")
                if (syncToken.isBlank()) throw IllegalArgumentException("Enter a sync token or sign in with password.")

                val res = transport.request(
                    method = "GET",
                    url = "$baseUrl/api/auth/status",
                    headers = mapOf(
                        "Authorization" to "Bearer ${syncToken.trim()}",
                        "Accept" to "application/json",
                    ),
                )
                if (res.code !in 200..299) {
                    throw IOException(extractError(res.code, res.body))
                }
                val root = json.parseToJsonElement(res.body) as? JsonObject
                val authenticated = root?.get("authenticated")?.jsonPrimitive?.booleanOrNull == true
                if (!authenticated) {
                    throw IOException("Server reachable, but Sync Token was rejected (401).")
                }
                Result.success("Connected to Fossquiz server!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun syncNow(forceFull: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
        val cfg = settingsManager.currentConfig()
        if (!cfg.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Sync server is not configured."))
        }

        syncMutex.withLock {
            lastAttemptedAt = System.currentTimeMillis()
            _uiState.value = _uiState.value.copy(isSyncing = true, lastError = null)
            try {
                val lastServerSync = if (forceFull) 0L else cfg.lastServerSyncAt
                val lastLocalPush = if (forceFull) 0L else cfg.lastLocalPushAt
                val pushStartedAt = System.currentTimeMillis()

                val outgoing = collectOutgoingChanges(lastLocalPush)
                val requestBody = json.encodeToString(
                    SyncRequestDto(
                        clientId = cfg.clientId,
                        deviceName = buildDeviceName(),
                        lastSyncAt = lastServerSync,
                        changes = outgoing,
                    ),
                )

                val res = transport.request(
                    method = "POST",
                    url = "${cfg.serverUrl}/api/sync",
                    headers = mapOf(
                        "Authorization" to "Bearer ${cfg.syncToken}",
                        "Content-Type" to "application/json; charset=UTF-8",
                        "Accept" to "application/json",
                    ),
                    body = requestBody,
                )
                if (res.code !in 200..299) {
                    throw IOException(extractError(res.code, res.body))
                }

                val response = json.decodeFromString<SyncResponseDto>(res.body)
                val pulledCount = applyIncomingChanges(response.changes)
                settingsManager.updateSyncCursors(
                    serverSyncAt = response.serverTime,
                    localPushAt = pushStartedAt,
                )

                if (pulledCount > 0) {
                    runCatching { StreakWidgetProvider.notifyStreakChanged(appContext) }
                }

                val pushedCount = outgoing.sets.size + outgoing.cards.size +
                    outgoing.cardStats.size + outgoing.sessions.size +
                    outgoing.spanishVocab.size + outgoing.tombstones.size
                val summary = "Synced · pushed $pushedCount, pulled $pulledCount"
                _uiState.value = SyncUiState(
                    isSyncing = false,
                    lastSuccessAt = response.serverTime,
                    lastSummary = summary,
                    lastError = null,
                )
                Result.success(summary)
            } catch (e: CancellationException) {
                _uiState.value = _uiState.value.copy(isSyncing = false)
                throw e
            } catch (e: Exception) {
                val msg = e.message ?: "Sync failed"
                _uiState.value = _uiState.value.copy(isSyncing = false, lastError = msg)
                if (cfg.autoSyncEnabled) {
                    SyncWorker.enqueueWhenConnected(appContext)
                }
                Result.failure(e)
            }
        }
    }

    private suspend fun collectOutgoingChanges(sinceLocalAt: Long): SyncChangesDto {
        val studyDao = db.studyDao()
        val spanishDao = db.spanishVocabDao()

        val filterTs: (Long) -> Boolean = { ts -> sinceLocalAt == 0L || ts > sinceLocalAt }

        val sets = studyDao.getAllSetsDirect()
            .filter { filterTs(it.updatedAt) }
            .map { StudySetDto.fromEntity(it) }

        val cards = studyDao.getAllCardsDirect()
            .filter { filterTs(it.updatedAt) }
            .map { CardDto.fromEntity(it) }

        val cardStats = studyDao.getAllCardStatsDirect()
            .filter { filterTs(maxOf(it.updatedAt, it.lastStudiedAt)) }
            .map { CardStatDto.fromEntity(it) }

        val sessions = studyDao.getAllSessionsDirect()
            .filter { filterTs(maxOf(it.updatedAt, it.timestamp)) }
            .map { StudySessionDto.fromEntity(it) }

        val spanishVocab = spanishDao.getAll()
            .filter { row ->
                if (sinceLocalAt == 0L) {
                    row.updatedAt > 0L || row.reps > 0 || row.lapses > 0
                } else {
                    row.updatedAt > sinceLocalAt
                }
            }
            .map { SpanishVocabDto.fromEntity(it) }

        val tombstones = studyDao.getAllTombstones()
            .filter { filterTs(it.deletedAt) }
            .map { TombstoneDto.fromEntity(it) }

        val scope = appSettings.dailyStudyScope.value
        val scopeDto = if (scope.updatedAt > sinceLocalAt) {
            DailyStudyScopeDto.fromDomain(scope)
        } else {
            null
        }

        return SyncChangesDto(
            sets = sets,
            cards = cards,
            cardStats = cardStats,
            sessions = sessions,
            spanishVocab = spanishVocab,
            dailyStudyScope = scopeDto,
            tombstones = tombstones,
        )
    }

    private suspend fun applyIncomingChanges(changes: SyncChangesDto): Int {
        val studyDao = db.studyDao()
        val spanishDao = db.spanishVocabDao()
        var applied = 0

        db.withTransaction {
            // 1. Tombstones
            for (t in changes.tombstones) {
                val existingTomb = studyDao.getTombstone(t.entityType, t.entityId)
                if (existingTomb != null && existingTomb.deletedAt >= t.deletedAt) continue

                when (t.entityType) {
                    "study_set" -> {
                        val cur = studyDao.getSet(t.entityId)
                        if (cur == null || t.deletedAt >= cur.updatedAt) {
                            studyDao.deleteCardsForSet(t.entityId)
                            studyDao.deleteSetById(t.entityId)
                            studyDao.upsertTombstone(t.toEntity())
                            applied++
                        }
                    }
                    "card" -> {
                        val cur = studyDao.getCard(t.entityId)
                        if (cur == null || t.deletedAt >= cur.updatedAt) {
                            studyDao.deleteCardById(t.entityId)
                            studyDao.upsertTombstone(t.toEntity())
                            applied++
                        }
                    }
                    "study_session" -> {
                        val cur = studyDao.getSession(t.entityId)
                        if (cur == null || t.deletedAt >= maxOf(cur.updatedAt, cur.timestamp)) {
                            studyDao.deleteSessionById(t.entityId)
                            studyDao.upsertTombstone(t.toEntity())
                            applied++
                        }
                    }
                    "spanish_vocab" -> {
                        val cur = spanishDao.getById(t.entityId)
                        if (cur == null || t.deletedAt >= cur.updatedAt) {
                            spanishDao.deleteById(t.entityId)
                            studyDao.upsertTombstone(t.toEntity())
                            applied++
                        }
                    }
                }
            }

            // 2. Study sets
            for (s in changes.sets) {
                val tomb = studyDao.getTombstone("study_set", s.id)
                if (tomb != null && tomb.deletedAt >= s.updatedAt) continue
                val cur = studyDao.getSet(s.id)
                if (cur == null) {
                    if (tomb != null) studyDao.deleteTombstone("study_set", s.id)
                    studyDao.upsertSet(s.toEntity())
                    applied++
                } else {
                    val mergedBest = mergeBestMatch(cur.bestMatchMillis, s.bestMatchMillis)
                    if (s.updatedAt > cur.updatedAt) {
                        studyDao.upsertSet(s.toEntity().copy(bestMatchMillis = mergedBest))
                        applied++
                    } else if (mergedBest != cur.bestMatchMillis) {
                        studyDao.upsertSet(cur.copy(bestMatchMillis = mergedBest))
                        applied++
                    }
                }
            }

            // 3. Cards
            for (c in changes.cards) {
                val setTomb = studyDao.getTombstone("study_set", c.setId)
                if (setTomb != null && setTomb.deletedAt >= c.updatedAt) continue
                val cardTomb = studyDao.getTombstone("card", c.id)
                if (cardTomb != null && cardTomb.deletedAt >= c.updatedAt) continue
                if (studyDao.getSet(c.setId) == null) continue

                val cur = studyDao.getCard(c.id)
                if (cur == null || c.updatedAt > cur.updatedAt) {
                    if (cardTomb != null) studyDao.deleteTombstone("card", c.id)
                    studyDao.upsertCards(listOf(c.toEntity()))
                    applied++
                }
            }

            // 4. Card stats (smart merge)
            for (st in changes.cardStats) {
                if (studyDao.getCard(st.cardId) == null) continue
                val cur = studyDao.getCardStat(st.cardId)
                if (cur == null) {
                    studyDao.upsertCardStat(st.toEntity())
                    applied++
                } else {
                    val incomingNewer = maxOf(st.updatedAt, st.lastStudiedAt) >
                        maxOf(cur.updatedAt, cur.lastStudiedAt)
                    val merged = CardStatEntity(
                        cardId = st.cardId,
                        setId = st.setId,
                        failCount = maxOf(cur.failCount, st.failCount),
                        successCount = maxOf(cur.successCount, st.successCount),
                        consecutiveCorrect = if (incomingNewer) st.consecutiveCorrect else cur.consecutiveCorrect,
                        isDifficult = if (incomingNewer) st.isDifficult else cur.isDifficult,
                        lastFailedAt = maxOf(cur.lastFailedAt, st.lastFailedAt),
                        lastStudiedAt = maxOf(cur.lastStudiedAt, st.lastStudiedAt),
                        updatedAt = maxOf(cur.updatedAt, st.updatedAt),
                    )
                    if (merged != cur) {
                        studyDao.upsertCardStat(merged)
                        applied++
                    }
                }
            }

            // 5. Study sessions
            for (sess in changes.sessions) {
                val tomb = studyDao.getTombstone("study_session", sess.id)
                val incomingTs = maxOf(sess.updatedAt, sess.timestamp)
                if (tomb != null && tomb.deletedAt >= incomingTs) continue
                val cur = studyDao.getSession(sess.id)
                if (cur == null || incomingTs > maxOf(cur.updatedAt, cur.timestamp)) {
                    if (tomb != null) studyDao.deleteTombstone("study_session", sess.id)
                    studyDao.insertSession(sess.toEntity())
                    applied++
                }
            }

            // 6. Spanish vocab
            for (v in changes.spanishVocab) {
                val tomb = studyDao.getTombstone("spanish_vocab", v.id)
                if (tomb != null && tomb.deletedAt >= v.updatedAt) continue
                val cur = spanishDao.getById(v.id)
                if (cur == null) {
                    if (tomb != null) studyDao.deleteTombstone("spanish_vocab", v.id)
                    spanishDao.upsert(v.toEntity())
                    applied++
                } else {
                    val incomingStudied = v.reps > 0 || v.lapses > 0 || v.stability > 0.0
                    val curStudied = cur.reps > 0 || cur.lapses > 0 || cur.stability > 0.0
                    if (!incomingStudied && curStudied && v.updatedAt <= cur.updatedAt) continue
                    val shouldApply = v.updatedAt > cur.updatedAt ||
                        (v.updatedAt == cur.updatedAt && v.reps + v.lapses > cur.reps + cur.lapses)
                    if (shouldApply) {
                        spanishDao.upsert(v.toEntity())
                        applied++
                    }
                }
            }
        }

        changes.dailyStudyScope?.let { remoteScope ->
            val current = appSettings.dailyStudyScope.value
            if (remoteScope.updatedAt > current.updatedAt) {
                appSettings.applySyncedDailyStudyScope(remoteScope.toDomain())
                applied++
            }
        }

        return applied
    }

    private fun buildDeviceName(): String {
        val mfg = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        return when {
            mfg.isBlank() && model.isBlank() -> "Android Device"
            model.startsWith(mfg, ignoreCase = true) -> model
            else -> "$mfg $model".trim()
        }
    }

    private fun extractError(code: Int, rawBody: String): String {
        val parsed = runCatching {
            val obj = json.parseToJsonElement(rawBody) as? JsonObject
            obj?.get("error")?.jsonPrimitive?.contentOrNull
        }.getOrNull()
        return if (!parsed.isNullOrBlank()) "HTTP $code: $parsed" else "HTTP $code"
    }

    companion object {
        internal fun mergeBestMatch(a: Long, b: Long): Long = when {
            a > 0L && b > 0L -> minOf(a, b)
            else -> maxOf(a, b)
        }

        private object UrlConnectionSyncTransport : SyncHttpTransport {
            override fun request(
                method: String,
                url: String,
                headers: Map<String, String>,
                body: String?,
            ): HttpResult {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    for ((k, v) in headers) setRequestProperty(k, v)
                    if (body != null) doOutput = true
                }
                return try {
                    if (body != null) {
                        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    }
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                    val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    HttpResult(code, text)
                } finally {
                    conn.disconnect()
                }
            }
        }
    }
}
