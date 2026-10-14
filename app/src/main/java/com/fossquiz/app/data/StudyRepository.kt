package com.fossquiz.app.data

import android.content.Context
import androidx.room.withTransaction
import com.fossquiz.app.widget.StreakWidgetProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.util.UUID

class StudyRepository(
    private val db: AppDatabase,
    private val dao: StudyDao,
    private val appContext: Context,
) {
    fun observeLibrary(): Flow<List<LibrarySet>> {
        return combine(dao.observeSets(), dao.observeAllCards()) { sets, cards ->
            val bySet = cards.groupBy { it.setId }
            sets.map { set ->
                LibrarySet(
                    set = set,
                    cards = bySet[set.id].orEmpty().sortedBy { it.position },
                )
            }
        }
    }

    suspend fun getAllSets(): List<LibrarySet> = observeLibrary().first()

    fun observeSet(id: String): Flow<StudySetEntity?> = dao.observeSet(id)

    fun observeCards(setId: String): Flow<List<CardEntity>> = dao.observeCards(setId)

    suspend fun getSet(id: String): StudySetEntity? = dao.getSet(id)

    suspend fun getCards(setId: String): List<CardEntity> = dao.getCards(setId)

    suspend fun save(set: StudySetEntity, cards: List<CardEntity>) {
        db.withTransaction {
            dao.upsertSet(set)
            dao.deleteCardsForSet(set.id)
            if (cards.isNotEmpty()) dao.upsertCards(cards)
        }
    }

    suspend fun updateCard(card: CardEntity) = dao.updateCard(card)

    suspend fun deleteSet(id: String) {
        db.withTransaction {
            dao.deleteCardsForSet(id)
            dao.deleteSetById(id)
        }
    }

    suspend fun setBestMatch(id: String, millis: Long) = dao.updateBestMatch(id, millis)

    // History methods
    fun observeHistory(setId: String? = null): Flow<List<StudySessionEntity>> {
        return if (setId != null) dao.observeSessionsForSet(setId) else dao.observeAllSessions()
    }

    suspend fun getAllSessions(): List<StudySessionEntity> = dao.getAllSessionsDirect()

    suspend fun logSession(session: StudySessionEntity) {
        dao.insertSession(session)
        StreakWidgetProvider.notifyStreakChanged(appContext)
    }

    suspend fun getSession(id: String): StudySessionEntity? = dao.getSession(id)

    suspend fun updateSessionScore(id: String, correctCount: Int, scorePercent: Int) {
        dao.updateSessionScore(id, correctCount, scorePercent)
        StreakWidgetProvider.notifyStreakChanged(appContext)
    }

    suspend fun deleteSession(id: String) {
        dao.deleteSessionById(id)
        StreakWidgetProvider.notifyStreakChanged(appContext)
    }

    suspend fun clearHistory() {
        dao.clearAllSessions()
        StreakWidgetProvider.notifyStreakChanged(appContext)
    }

    suspend fun importAll(sets: List<ImportedSet>): List<String> {
        if (sets.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        return db.withTransaction {
            sets.mapIndexed { index, imported ->
                val id = UUID.randomUUID().toString()
                val stamp = now + index
                val entity = StudySetEntity(
                    id = id,
                    title = imported.title.ifBlank { "Imported vocabulary" },
                    description = imported.description,
                    languageAName = imported.languageAName.ifBlank { "Language A" },
                    languageBName = imported.languageBName.ifBlank { "Language B" },
                    createdAt = stamp,
                    updatedAt = stamp,
                )
                val cards = imported.cards.mapIndexed { position, card ->
                    CardEntity(
                        id = UUID.randomUUID().toString(),
                        setId = id,
                        languageA = card.languageA.trim(),
                        languageB = card.languageB.trim(),
                        notes = card.notes.trim(),
                        position = position,
                    )
                }
                dao.upsertSet(entity)
                if (cards.isNotEmpty()) dao.upsertCards(cards)
                id
            }
        }
    }

    suspend fun seedSampleIfEmpty() {
        val prefs = appContext.getSharedPreferences("fossquiz", Context.MODE_PRIVATE)
        if (prefs.getBoolean("seeded_sample", false)) return
        val existing = observeLibrary().first()
        if (existing.isEmpty()) {
            val raw = appContext.assets.open("sample-vocab.json").bufferedReader().use { it.readText() }
            importAll(VocabJson.parse(raw, "Sample greetings"))
        }
        prefs.edit().putBoolean("seeded_sample", true).apply()
    }
}
