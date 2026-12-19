package com.fossquiz.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "study_sets")
data class StudySetEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val languageAName: String = "Language A",
    val languageBName: String = "Language B",
    val createdAt: Long,
    val updatedAt: Long,
    val bestMatchMillis: Long = 0,
)

@Entity(
    tableName = "cards",
    foreignKeys = [
        ForeignKey(
            entity = StudySetEntity::class,
            parentColumns = ["id"],
            childColumns = ["setId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("setId")],
)
data class CardEntity(
    @PrimaryKey val id: String,
    val setId: String,
    val languageA: String,
    val languageB: String,
    val notes: String = "",
    val position: Int,
    val starred: Boolean = false,
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "study_history",
    indices = [
        Index("setId"),
        Index("timestamp"),
    ],
)
data class StudySessionEntity(
    @PrimaryKey val id: String,
    val setId: String,
    val setTitle: String,
    val mode: String, // "flashcards", "test", "learn", "match"
    val correctCount: Int,
    val totalCount: Int,
    val scorePercent: Int,
    val timestamp: Long,
    val durationSeconds: Long = 0,
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "card_stats",
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("setId"),
        Index("isDifficult"),
    ],
)
data class CardStatEntity(
    @PrimaryKey val cardId: String,
    val setId: String,
    val failCount: Int = 0,
    val successCount: Int = 0,
    val consecutiveCorrect: Int = 0,
    val isDifficult: Boolean = false,
    val lastFailedAt: Long = 0,
    val lastStudiedAt: Long = 0,
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "sync_tombstones",
    primaryKeys = ["entityType", "entityId"],
)
data class SyncTombstoneEntity(
    val entityType: String, // "study_set", "card", "study_session", "spanish_vocab"
    val entityId: String,
    val deletedAt: Long,
)

data class DifficultCardItem(
    val card: CardEntity,
    val stat: CardStatEntity,
    val setTitle: String,
    val languageAName: String,
    val languageBName: String,
)

data class LibrarySet(
    val set: StudySetEntity,
    val cards: List<CardEntity>,
)

data class VocabCard(
    val languageA: String,
    val languageB: String,
    val notes: String = "",
)

data class ImportedSet(
    val title: String,
    val description: String,
    val languageAName: String = "Language A",
    val languageBName: String = "Language B",
    val cards: List<VocabCard>,
)

class VocabImportException(message: String) : Exception(message)
