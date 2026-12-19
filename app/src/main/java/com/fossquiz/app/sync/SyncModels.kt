package com.fossquiz.app.sync

import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.CardStatEntity
import com.fossquiz.app.data.DailyStudyScope
import com.fossquiz.app.data.StudyScopeMode
import com.fossquiz.app.data.StudySessionEntity
import com.fossquiz.app.data.StudySetEntity
import com.fossquiz.app.data.SyncTombstoneEntity
import com.fossquiz.app.spanish.SpanishVocabEntity
import kotlinx.serialization.Serializable

@Serializable
data class StudySetDto(
    val id: String,
    val title: String,
    val description: String = "",
    val languageAName: String = "Language A",
    val languageBName: String = "Language B",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val bestMatchMillis: Long = 0L,
) {
    fun toEntity() = StudySetEntity(
        id = id,
        title = title,
        description = description,
        languageAName = languageAName.ifBlank { "Language A" },
        languageBName = languageBName.ifBlank { "Language B" },
        createdAt = createdAt,
        updatedAt = updatedAt,
        bestMatchMillis = bestMatchMillis,
    )

    companion object {
        fun fromEntity(e: StudySetEntity) = StudySetDto(
            id = e.id,
            title = e.title,
            description = e.description,
            languageAName = e.languageAName.ifBlank { "Language A" },
            languageBName = e.languageBName.ifBlank { "Language B" },
            createdAt = e.createdAt,
            updatedAt = e.updatedAt,
            bestMatchMillis = e.bestMatchMillis,
        )
    }
}

@Serializable
data class CardDto(
    val id: String,
    val setId: String,
    val languageA: String,
    val languageB: String,
    val notes: String = "",
    val position: Int = 0,
    val starred: Boolean = false,
    val updatedAt: Long = 0L,
) {
    fun toEntity() = CardEntity(
        id = id,
        setId = setId,
        languageA = languageA,
        languageB = languageB,
        notes = notes,
        position = position,
        starred = starred,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromEntity(e: CardEntity) = CardDto(
            id = e.id,
            setId = e.setId,
            languageA = e.languageA,
            languageB = e.languageB,
            notes = e.notes,
            position = e.position,
            starred = e.starred,
            updatedAt = e.updatedAt,
        )
    }
}

@Serializable
data class CardStatDto(
    val cardId: String,
    val setId: String,
    val failCount: Int = 0,
    val successCount: Int = 0,
    val consecutiveCorrect: Int = 0,
    val isDifficult: Boolean = false,
    val lastFailedAt: Long = 0L,
    val lastStudiedAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    fun toEntity() = CardStatEntity(
        cardId = cardId,
        setId = setId,
        failCount = failCount,
        successCount = successCount,
        consecutiveCorrect = consecutiveCorrect,
        isDifficult = isDifficult,
        lastFailedAt = lastFailedAt,
        lastStudiedAt = lastStudiedAt,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromEntity(e: CardStatEntity) = CardStatDto(
            cardId = e.cardId,
            setId = e.setId,
            failCount = e.failCount,
            successCount = e.successCount,
            consecutiveCorrect = e.consecutiveCorrect,
            isDifficult = e.isDifficult,
            lastFailedAt = e.lastFailedAt,
            lastStudiedAt = e.lastStudiedAt,
            updatedAt = maxOf(e.updatedAt, e.lastStudiedAt),
        )
    }
}

@Serializable
data class StudySessionDto(
    val id: String,
    val setId: String,
    val setTitle: String,
    val mode: String,
    val correctCount: Int = 0,
    val totalCount: Int = 0,
    val scorePercent: Int = 0,
    val timestamp: Long = 0L,
    val durationSeconds: Long = 0L,
    val updatedAt: Long = 0L,
) {
    fun toEntity() = StudySessionEntity(
        id = id,
        setId = setId,
        setTitle = setTitle,
        mode = mode,
        correctCount = correctCount,
        totalCount = totalCount,
        scorePercent = scorePercent,
        timestamp = timestamp,
        durationSeconds = durationSeconds,
        updatedAt = maxOf(updatedAt, timestamp),
    )

    companion object {
        fun fromEntity(e: StudySessionEntity) = StudySessionDto(
            id = e.id,
            setId = e.setId,
            setTitle = e.setTitle,
            mode = e.mode,
            correctCount = e.correctCount,
            totalCount = e.totalCount,
            scorePercent = e.scorePercent,
            timestamp = e.timestamp,
            durationSeconds = e.durationSeconds,
            updatedAt = maxOf(e.updatedAt, e.timestamp),
        )
    }
}

@Serializable
data class SpanishVocabDto(
    val id: String,
    val pos: String,
    val article: String? = null,
    val lemma: String,
    val genderRuleHint: String? = null,
    val germanTranslation: String,
    val englishTranslation: String? = null,
    val isCognate: Boolean = false,
    val frequencyRank: Int = 0,
    val exampleSpanish: String = "",
    val exampleClozeTarget: String = "",
    val exampleGerman: String = "",
    val exampleWordGlossesJson: String = "[]",
    val srsAlgorithm: String = "fsrs",
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val dueDate: String,
    val reps: Int = 0,
    val lapses: Int = 0,
    val sourceSetId: String? = null,
    val sourceSetTitle: String? = null,
    val contextNotes: String? = null,
    val updatedAt: Long = 0L,
) {
    fun toEntity() = SpanishVocabEntity(
        id = id,
        pos = pos,
        article = article,
        lemma = lemma,
        genderRuleHint = genderRuleHint,
        germanTranslation = germanTranslation,
        englishTranslation = englishTranslation,
        isCognate = isCognate,
        frequencyRank = frequencyRank,
        exampleSpanish = exampleSpanish,
        exampleClozeTarget = exampleClozeTarget,
        exampleGerman = exampleGerman,
        exampleWordGlossesJson = exampleWordGlossesJson,
        srsAlgorithm = srsAlgorithm,
        stability = stability,
        difficulty = difficulty,
        dueDate = dueDate,
        reps = reps,
        lapses = lapses,
        sourceSetId = sourceSetId,
        sourceSetTitle = sourceSetTitle,
        contextNotes = contextNotes,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromEntity(e: SpanishVocabEntity) = SpanishVocabDto(
            id = e.id,
            pos = e.pos,
            article = e.article,
            lemma = e.lemma,
            genderRuleHint = e.genderRuleHint,
            germanTranslation = e.germanTranslation,
            englishTranslation = e.englishTranslation,
            isCognate = e.isCognate,
            frequencyRank = e.frequencyRank,
            exampleSpanish = e.exampleSpanish,
            exampleClozeTarget = e.exampleClozeTarget,
            exampleGerman = e.exampleGerman,
            exampleWordGlossesJson = e.exampleWordGlossesJson,
            srsAlgorithm = e.srsAlgorithm,
            stability = e.stability,
            difficulty = e.difficulty,
            dueDate = e.dueDate,
            reps = e.reps,
            lapses = e.lapses,
            sourceSetId = e.sourceSetId,
            sourceSetTitle = e.sourceSetTitle,
            contextNotes = e.contextNotes,
            updatedAt = e.updatedAt,
        )
    }
}

@Serializable
data class DailyStudyScopeDto(
    val mode: String = "up_to_unit",
    val studiedUpToSetId: String? = null,
    val selectedSetIds: List<String> = emptyList(),
    val includeStarterDeck: Boolean = true,
    val updatedAt: Long = 0L,
) {
    fun toDomain() = DailyStudyScope(
        mode = StudyScopeMode.fromId(mode),
        studiedUpToSetId = studiedUpToSetId?.takeIf { it.isNotBlank() },
        selectedSetIds = selectedSetIds.toSet(),
        includeStarterDeck = includeStarterDeck,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromDomain(s: DailyStudyScope) = DailyStudyScopeDto(
            mode = s.mode.id,
            studiedUpToSetId = s.studiedUpToSetId,
            selectedSetIds = s.selectedSetIds.toList(),
            includeStarterDeck = s.includeStarterDeck,
            updatedAt = s.updatedAt,
        )
    }
}

@Serializable
data class TombstoneDto(
    val entityType: String,
    val entityId: String,
    val deletedAt: Long,
) {
    fun toEntity() = SyncTombstoneEntity(entityType, entityId, deletedAt)

    companion object {
        fun fromEntity(e: SyncTombstoneEntity) = TombstoneDto(e.entityType, e.entityId, e.deletedAt)
    }
}

@Serializable
data class SyncChangesDto(
    val sets: List<StudySetDto> = emptyList(),
    val cards: List<CardDto> = emptyList(),
    val cardStats: List<CardStatDto> = emptyList(),
    val sessions: List<StudySessionDto> = emptyList(),
    val spanishVocab: List<SpanishVocabDto> = emptyList(),
    val dailyStudyScope: DailyStudyScopeDto? = null,
    val tombstones: List<TombstoneDto> = emptyList(),
)

@Serializable
data class SyncRequestDto(
    val clientId: String,
    val deviceName: String? = null,
    val lastSyncAt: Long,
    val changes: SyncChangesDto = SyncChangesDto(),
)

object SyncPairingUri {
    /**
     * Parses a pairing link of the form `fossquiz://pair?url=<encoded>&token=<encoded>`.
     * Pure JVM implementation so it works identically in unit tests and on Android.
     */
    fun parse(raw: String?): Pair<String, String>? {
        val text = raw?.trim().orEmpty()
        if (!text.startsWith("fossquiz://pair", ignoreCase = true)) return null
        val qIdx = text.indexOf('?')
        if (qIdx < 0 || qIdx + 1 >= text.length) return null
        val params = LinkedHashMap<String, String>()
        for (pair in text.substring(qIdx + 1).split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val k = java.net.URLDecoder.decode(pair.substring(0, eq), "UTF-8").lowercase()
            val v = java.net.URLDecoder.decode(pair.substring(eq + 1), "UTF-8").trim()
            if (v.isNotEmpty()) params[k] = v
        }
        val url = params["url"]?.let { SyncSettingsManager.normalizeServerUrl(it) }.orEmpty()
        val token = params["token"].orEmpty()
        return if (url.isNotBlank() && token.isNotBlank()) url to token else null
    }
}

@Serializable
data class SyncResponseDto(
    val serverTime: Long,
    val changes: SyncChangesDto = SyncChangesDto(),
)

data class SyncConfig(
    val serverUrl: String = "",
    val syncToken: String = "",
    val autoSyncEnabled: Boolean = true,
    val clientId: String = "",
    val lastServerSyncAt: Long = 0L,
    val lastLocalPushAt: Long = 0L,
) {
    val isConfigured: Boolean
        get() = serverUrl.isNotBlank() && syncToken.isNotBlank()
}

data class SyncUiState(
    val isSyncing: Boolean = false,
    val lastSuccessAt: Long = 0L,
    val lastSummary: String? = null,
    val lastError: String? = null,
)
