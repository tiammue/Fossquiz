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
