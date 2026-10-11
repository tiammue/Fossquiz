package com.fossquiz.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    @Query("SELECT * FROM study_sets ORDER BY updatedAt DESC")
    fun observeSets(): Flow<List<StudySetEntity>>

    @Query("SELECT * FROM cards ORDER BY position ASC")
    fun observeAllCards(): Flow<List<CardEntity>>

    @Query("SELECT * FROM study_sets WHERE id = :id")
    fun observeSet(id: String): Flow<StudySetEntity?>

    @Query("SELECT * FROM cards WHERE setId = :setId ORDER BY position ASC")
    fun observeCards(setId: String): Flow<List<CardEntity>>

    @Query("SELECT * FROM study_sets WHERE id = :id")
    suspend fun getSet(id: String): StudySetEntity?

    @Query("SELECT * FROM cards WHERE setId = :setId ORDER BY position ASC")
    suspend fun getCards(setId: String): List<CardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSet(set: StudySetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCards(cards: List<CardEntity>)

    @Update
    suspend fun updateCard(card: CardEntity)

    @Query("DELETE FROM cards WHERE setId = :setId")
    suspend fun deleteCardsForSet(setId: String)

    @Query("DELETE FROM study_sets WHERE id = :id")
    suspend fun deleteSetById(id: String)

    @Query("UPDATE study_sets SET bestMatchMillis = :millis WHERE id = :id")
    suspend fun updateBestMatch(id: String, millis: Long)
}
