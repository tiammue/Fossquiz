package com.fossquiz.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

import com.fossquiz.app.spanish.SpanishVocabDao
import com.fossquiz.app.spanish.SpanishVocabEntity

@Database(
    entities = [
        StudySetEntity::class,
        CardEntity::class,
        StudySessionEntity::class,
        CardStatEntity::class,
        SpanishVocabEntity::class,
        SyncTombstoneEntity::class,
    ],
    version = 7,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun studyDao(): StudyDao
    abstract fun spanishVocabDao(): SpanishVocabDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE study_sets ADD COLUMN languageAName TEXT NOT NULL DEFAULT 'Language A'",
                )
                db.execSQL(
                    "ALTER TABLE study_sets ADD COLUMN languageBName TEXT NOT NULL DEFAULT 'Language B'",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cards_new (
                        id TEXT NOT NULL PRIMARY KEY,
                        setId TEXT NOT NULL,
                        languageA TEXT NOT NULL,
                        languageB TEXT NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        position INTEGER NOT NULL,
                        starred INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(setId) REFERENCES study_sets(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO cards_new (id, setId, languageA, languageB, notes, position, starred)
                    SELECT id, setId, term, definition, '', position, starred FROM cards
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE cards")
                db.execSQL("ALTER TABLE cards_new RENAME TO cards")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cards_setId ON cards(setId)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS study_history (
                        id TEXT NOT NULL PRIMARY KEY,
                        setId TEXT NOT NULL,
                        setTitle TEXT NOT NULL,
                        mode TEXT NOT NULL,
                        correctCount INTEGER NOT NULL,
                        totalCount INTEGER NOT NULL,
                        scorePercent INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL,
                        durationSeconds INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_study_history_setId ON study_history(setId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_study_history_timestamp ON study_history(timestamp)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS card_stats (
                        cardId TEXT NOT NULL PRIMARY KEY,
                        setId TEXT NOT NULL,
                        failCount INTEGER NOT NULL,
                        successCount INTEGER NOT NULL,
                        consecutiveCorrect INTEGER NOT NULL,
                        isDifficult INTEGER NOT NULL,
                        lastFailedAt INTEGER NOT NULL,
                        lastStudiedAt INTEGER NOT NULL,
                        FOREIGN KEY(cardId) REFERENCES cards(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_card_stats_setId ON card_stats(setId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_card_stats_isDifficult ON card_stats(isDifficult)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS spanish_vocab (
                        id TEXT NOT NULL PRIMARY KEY,
                        pos TEXT NOT NULL,
                        article TEXT,
                        lemma TEXT NOT NULL,
                        genderRuleHint TEXT,
                        germanTranslation TEXT NOT NULL,
                        englishTranslation TEXT,
                        isCognate INTEGER NOT NULL,
                        frequencyRank INTEGER NOT NULL,
                        exampleSpanish TEXT NOT NULL,
                        exampleClozeTarget TEXT NOT NULL,
                        exampleGerman TEXT NOT NULL,
                        exampleWordGlossesJson TEXT NOT NULL,
                        srsAlgorithm TEXT NOT NULL,
                        stability REAL NOT NULL,
                        difficulty REAL NOT NULL,
                        dueDate TEXT NOT NULL,
                        reps INTEGER NOT NULL,
                        lapses INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_spanish_vocab_frequencyRank ON spanish_vocab(frequencyRank)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_spanish_vocab_dueDate ON spanish_vocab(dueDate)")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE spanish_vocab ADD COLUMN sourceSetId TEXT")
                db.execSQL("ALTER TABLE spanish_vocab ADD COLUMN sourceSetTitle TEXT")
                db.execSQL("ALTER TABLE spanish_vocab ADD COLUMN contextNotes TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_spanish_vocab_sourceSetId ON spanish_vocab(sourceSetId)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE card_stats ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE study_history ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE spanish_vocab ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE cards SET updatedAt = COALESCE(
                        (SELECT updatedAt FROM study_sets WHERE study_sets.id = cards.setId),
                        0
                    )
                    """.trimIndent(),
                )
                db.execSQL("UPDATE card_stats SET updatedAt = lastStudiedAt")
                db.execSQL("UPDATE study_history SET updatedAt = timestamp")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_tombstones (
                        entityType TEXT NOT NULL,
                        entityId TEXT NOT NULL,
                        deletedAt INTEGER NOT NULL,
                        PRIMARY KEY(entityType, entityId)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "fossquiz.db",
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                )
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
