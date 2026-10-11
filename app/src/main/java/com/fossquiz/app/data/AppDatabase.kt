package com.fossquiz.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [StudySetEntity::class, CardEntity::class],
    version = 2,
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

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "fossquiz.db",
            )
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
