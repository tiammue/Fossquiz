package com.fossquiz.app.spanish

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SpanishVocabDao {
    @Query("SELECT * FROM spanish_vocab ORDER BY frequencyRank ASC")
    fun observeAll(): Flow<List<SpanishVocabEntity>>

    @Query("SELECT * FROM spanish_vocab ORDER BY frequencyRank ASC")
    suspend fun getAll(): List<SpanishVocabEntity>

    @Query("SELECT COUNT(*) FROM spanish_vocab")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(item: SpanishVocabEntity)

    @Upsert
    suspend fun upsertAll(items: List<SpanishVocabEntity>)

    @Query("DELETE FROM spanish_vocab")
    suspend fun clearAll()
}
