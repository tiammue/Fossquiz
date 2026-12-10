package com.fossquiz.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StudySetEntity::class,
        CardEntity::class,
        StudySessionEntity::class,
        CardStatEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun studyDao(): StudyDao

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

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "fossquiz.db",
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
