package com.fossquiz.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    @Query("SELECT * FROM study_sets ORDER BY updatedAt DESC")
    fun observeSets(): Flow<List<StudySetEntity>>

    @Query("SELECT * FROM study_sets ORDER BY updatedAt DESC")
    suspend fun getAllSetsDirect(): List<StudySetEntity>

    @Query("SELECT * FROM study_sets WHERE id = :id")
    fun observeSet(id: String): Flow<StudySetEntity?>

    @Query("SELECT * FROM study_sets WHERE id = :id")
    suspend fun getSet(id: String): StudySetEntity?

    @Upsert
    suspend fun upsertSet(set: StudySetEntity)

    @Query("DELETE FROM study_sets WHERE id = :id")
    suspend fun deleteSetById(id: String)

    @Query("UPDATE study_sets SET bestMatchMillis = :millis, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateBestMatch(id: String, millis: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM cards WHERE setId = :setId ORDER BY position ASC")
    fun observeCards(setId: String): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE setId = :setId ORDER BY position ASC")
    suspend fun getCards(setId: String): List<CardEntity>

    @Query("SELECT * FROM cards ORDER BY setId, position ASC")
    fun observeAllCards(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards ORDER BY setId, position ASC")
    suspend fun getAllCardsDirect(): List<CardEntity>

    @Query("SELECT * FROM cards WHERE id = :cardId")
    suspend fun getCard(cardId: String): CardEntity?

    @Upsert
    suspend fun upsertCards(cards: List<CardEntity>)

    @Update
    suspend fun updateCard(card: CardEntity)

    @Query("DELETE FROM cards WHERE setId = :setId")
    suspend fun deleteCardsForSet(setId: String)

    @Query("DELETE FROM cards WHERE id = :cardId")
    suspend fun deleteCardById(cardId: String)

    // Card performance & difficult words stats
    @Query("SELECT * FROM card_stats")
    fun observeAllCardStats(): Flow<List<CardStatEntity>>

    @Query("SELECT * FROM card_stats")
    suspend fun getAllCardStatsDirect(): List<CardStatEntity>

    @Query("SELECT * FROM card_stats WHERE setId = :setId")
    fun observeCardStatsForSet(setId: String): Flow<List<CardStatEntity>>

    @Query("SELECT * FROM card_stats WHERE isDifficult = 1 ORDER BY failCount DESC, lastFailedAt DESC")
    fun observeDifficultCardStats(): Flow<List<CardStatEntity>>

    @Query("SELECT * FROM card_stats WHERE isDifficult = 1 ORDER BY failCount DESC, lastFailedAt DESC")
    suspend fun getDifficultCardStats(): List<CardStatEntity>

    @Query("SELECT * FROM card_stats WHERE cardId = :cardId")
    suspend fun getCardStat(cardId: String): CardStatEntity?

    @Upsert
    suspend fun upsertCardStat(stat: CardStatEntity)

    @Upsert
    suspend fun upsertCardStats(stats: List<CardStatEntity>)

    @Query("UPDATE card_stats SET isDifficult = 0, consecutiveCorrect = 0, lastStudiedAt = :now, updatedAt = :now WHERE isDifficult = 1")
    suspend fun clearAllDifficultFlags(now: Long = System.currentTimeMillis())

    @Query("UPDATE card_stats SET isDifficult = 0, consecutiveCorrect = 0, lastStudiedAt = :now, updatedAt = :now WHERE setId = :setId AND isDifficult = 1")
    suspend fun clearDifficultFlagsForSet(setId: String, now: Long = System.currentTimeMillis())

    // History methods
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySessionEntity)

    @Query("SELECT * FROM study_history ORDER BY timestamp DESC")
    fun observeAllSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_history ORDER BY timestamp DESC")
    suspend fun getAllSessionsDirect(): List<StudySessionEntity>

    @Query("SELECT * FROM study_history WHERE setId = :setId ORDER BY timestamp DESC")
    fun observeSessionsForSet(setId: String): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_history WHERE id = :id")
    suspend fun getSession(id: String): StudySessionEntity?

    @Query("DELETE FROM study_history WHERE id = :id")
    suspend fun deleteSessionById(id: String)

    @Query("DELETE FROM study_history")
    suspend fun clearAllSessions()

    @Query("UPDATE study_history SET correctCount = :correctCount, scorePercent = :scorePercent, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSessionScore(id: String, correctCount: Int, scorePercent: Int, updatedAt: Long = System.currentTimeMillis())

    // Sync tombstones
    @Query("SELECT * FROM sync_tombstones")
    suspend fun getAllTombstones(): List<SyncTombstoneEntity>

    @Query("SELECT * FROM sync_tombstones WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun getTombstone(entityType: String, entityId: String): SyncTombstoneEntity?

    @Upsert
    suspend fun upsertTombstone(tombstone: SyncTombstoneEntity)

    @Upsert
    suspend fun upsertTombstones(tombstones: List<SyncTombstoneEntity>)

    @Query("DELETE FROM sync_tombstones WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun deleteTombstone(entityType: String, entityId: String)
}
