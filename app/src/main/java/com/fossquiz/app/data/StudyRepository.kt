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
    @Volatile
    var onLocalMutation: (() -> Unit)? = null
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

    suspend fun getSetsByIds(ids: List<String>): List<LibrarySet> {
        if (ids.isEmpty()) return emptyList()
        val idOrder = ids.distinct()
        val all = getAllSets().associateBy { it.set.id }
        return idOrder.mapNotNull { all[it] }
    }

    suspend fun save(set: StudySetEntity, cards: List<CardEntity>) {
        val now = maxOf(set.updatedAt, System.currentTimeMillis())
        val stampedSet = set.copy(updatedAt = now)
        val stampedCards = cards.map { it.copy(updatedAt = now) }
        db.withTransaction {
            dao.upsertSet(stampedSet)
            dao.deleteTombstone("study_set", stampedSet.id)
            val existingIds = dao.getCards(stampedSet.id).map { it.id }.toSet()
            val keepIds = stampedCards.map { it.id }.toSet()
            for (removedId in existingIds - keepIds) {
                dao.deleteCardById(removedId)
                dao.upsertTombstone(SyncTombstoneEntity("card", removedId, now))
            }
            if (stampedCards.isNotEmpty()) {
                dao.upsertCards(stampedCards)
                for (card in stampedCards) {
                    dao.deleteTombstone("card", card.id)
                }
            }
        }
        onLocalMutation?.invoke()
    }

    suspend fun updateCard(card: CardEntity) {
        val stamped = card.copy(updatedAt = System.currentTimeMillis())
        dao.updateCard(stamped)
        onLocalMutation?.invoke()
    }

    suspend fun deleteSet(id: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.deleteCardsForSet(id)
            dao.deleteSetById(id)
            dao.upsertTombstone(SyncTombstoneEntity("study_set", id, now))
        }
        FlashcardProgressManager.clearProgress(appContext, id)
        FlashcardProgressManager.clearLastStudiedIfMatches(appContext, id)
        StudyMistakesManager.clearSet(appContext, id)
        StreakWidgetProvider.notifyStreakChanged(appContext)
        onLocalMutation?.invoke()
    }

    // Difficult words & card stats methods
    fun observeCardStatsForSet(setId: String): Flow<Map<String, CardStatEntity>> {
        return combine(dao.observeCardStatsForSet(setId)) { (stats) ->
            stats.associateBy { it.cardId }
        }
    }

    fun observeDifficultCards(setId: String? = null): Flow<List<DifficultCardItem>> {
        return combine(
            dao.observeSets(),
            dao.observeAllCards(),
            dao.observeDifficultCardStats(),
        ) { sets, cards, stats ->
            val setMap = sets.associateBy { it.id }
            val cardMap = cards.associateBy { it.id }
            stats.mapNotNull { stat ->
                if (setId != null && stat.setId != setId) return@mapNotNull null
                val card = cardMap[stat.cardId] ?: return@mapNotNull null
                val set = setMap[card.setId] ?: return@mapNotNull null
                if (card.languageA.isBlank() || card.languageB.isBlank()) return@mapNotNull null
                DifficultCardItem(
                    card = card,
                    stat = stat,
                    setTitle = set.title,
                    languageAName = set.languageAName.ifBlank { "Language A" },
                    languageBName = set.languageBName.ifBlank { "Language B" },
                )
            }
        }
    }

    suspend fun getDifficultCards(setIds: Set<String>? = null): List<DifficultCardItem> {
        val all = observeDifficultCards(null).first()
        return if (setIds.isNullOrEmpty()) all else all.filter { it.card.setId in setIds }
    }

    suspend fun recordCardResult(cardId: String, setId: String, correct: Boolean): CardStatEntity {
        val result = db.withTransaction {
            val existing = dao.getCardStat(cardId)
            val updated = DifficultWordsPolicy.recordResult(
                existing = existing,
                cardId = cardId,
                setId = setId,
                correct = correct,
            )
            dao.upsertCardStat(updated)
            updated
        }
        onLocalMutation?.invoke()
        return result
    }

    suspend fun recordBatchCardResults(results: List<Triple<String, String, Boolean>>) {
        if (results.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            val updatedList = mutableListOf<CardStatEntity>()
            val cache = mutableMapOf<String, CardStatEntity?>()
            for ((cardId, setId, correct) in results) {
                val existing = if (cache.containsKey(cardId)) cache[cardId] else dao.getCardStat(cardId)
                val updated = DifficultWordsPolicy.recordResult(
                    existing = existing,
                    cardId = cardId,
                    setId = setId,
                    correct = correct,
                    now = now,
                )
                cache[cardId] = updated
            }
            updatedList.addAll(cache.values.filterNotNull())
            if (updatedList.isNotEmpty()) dao.upsertCardStats(updatedList)
        }
        onLocalMutation?.invoke()
    }

    suspend fun setCardDifficult(cardId: String, setId: String, difficult: Boolean) {
        db.withTransaction {
            val existing = dao.getCardStat(cardId)
            val updated = DifficultWordsPolicy.setManualDifficult(
                existing = existing,
                cardId = cardId,
                setId = setId,
                difficult = difficult,
            )
            dao.upsertCardStat(updated)
        }
        onLocalMutation?.invoke()
    }

    suspend fun clearDifficultWords(setId: String? = null) {
        val now = System.currentTimeMillis()
        if (setId != null) {
            dao.clearDifficultFlagsForSet(setId, now)
        } else {
            dao.clearAllDifficultFlags(now)
        }
        onLocalMutation?.invoke()
    }

    suspend fun recordSpanishVocabTombstones(ids: List<String>, deletedAt: Long) {
        if (ids.isEmpty()) return
        dao.upsertTombstones(ids.map { SyncTombstoneEntity("spanish_vocab", it, deletedAt) })
    }

    suspend fun clearSpanishVocabTombstones(ids: List<String>) {
        for (id in ids) {
            dao.deleteTombstone("spanish_vocab", id)
        }
    }

    suspend fun setBestMatch(id: String, millis: Long) {
        dao.updateBestMatch(id, millis)
        onLocalMutation?.invoke()
    }

    // History methods
    fun observeHistory(setId: String? = null): Flow<List<StudySessionEntity>> {
        return if (setId != null) dao.observeSessionsForSet(setId) else dao.observeAllSessions()
    }

    suspend fun getAllSessions(): List<StudySessionEntity> = dao.getAllSessionsDirect()

    suspend fun logSession(session: StudySessionEntity) {
        val stamped = session.copy(updatedAt = maxOf(session.updatedAt, System.currentTimeMillis()))
        db.withTransaction {
            dao.insertSession(stamped)
            dao.deleteTombstone("study_session", stamped.id)
        }
        StreakWidgetProvider.notifyStreakChanged(appContext)
        onLocalMutation?.invoke()
    }

    suspend fun getSession(id: String): StudySessionEntity? = dao.getSession(id)

    suspend fun updateSessionScore(id: String, correctCount: Int, scorePercent: Int) {
        dao.updateSessionScore(id, correctCount, scorePercent, System.currentTimeMillis())
        StreakWidgetProvider.notifyStreakChanged(appContext)
        onLocalMutation?.invoke()
    }

    suspend fun deleteSession(id: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.deleteSessionById(id)
            dao.upsertTombstone(SyncTombstoneEntity("study_session", id, now))
        }
        StreakWidgetProvider.notifyStreakChanged(appContext)
        onLocalMutation?.invoke()
    }

    suspend fun clearHistory() {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val all = dao.getAllSessionsDirect()
            for (s in all) {
                dao.upsertTombstone(SyncTombstoneEntity("study_session", s.id, now))
            }
            dao.clearAllSessions()
        }
        StreakWidgetProvider.notifyStreakChanged(appContext)
        onLocalMutation?.invoke()
    }

    suspend fun importAll(sets: List<ImportedSet>): List<String> {
        if (sets.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val ids = db.withTransaction {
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
                        updatedAt = stamp,
                    )
                }
                dao.upsertSet(entity)
                if (cards.isNotEmpty()) dao.upsertCards(cards)
                id
            }
        }
        onLocalMutation?.invoke()
        return ids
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
