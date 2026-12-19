package com.fossquiz.app

import android.app.Application
import com.fossquiz.app.ai.AiClient
import com.fossquiz.app.ai.AiSettingsManager
import com.fossquiz.app.data.AppDatabase
import com.fossquiz.app.data.AppSettings
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.spanish.SpanishVocabRepository
import com.fossquiz.app.sync.SyncManager
import com.fossquiz.app.sync.SyncSettingsManager
import com.fossquiz.app.sync.SyncWorker
import com.fossquiz.app.update.UpdateChecker

class FossquizApp : Application() {
    lateinit var repository: StudyRepository
        private set
    lateinit var spanishRepository: SpanishVocabRepository
        private set
    lateinit var updateChecker: UpdateChecker
        private set
    lateinit var appSettings: AppSettings
        private set
    lateinit var aiSettingsManager: AiSettingsManager
        private set
    lateinit var aiClient: AiClient
        private set
    lateinit var syncSettingsManager: SyncSettingsManager
        private set
    lateinit var syncManager: SyncManager
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.create(this)
        appSettings = AppSettings(this)
        repository = StudyRepository(database, database.studyDao(), this)
        spanishRepository = SpanishVocabRepository(database.spanishVocabDao(), repository, appSettings)
        updateChecker = UpdateChecker(this)
        aiSettingsManager = AiSettingsManager(this)
        aiClient = AiClient()
        syncSettingsManager = SyncSettingsManager(this)
        syncManager = SyncManager(
            appContext = this,
            db = database,
            appSettings = appSettings,
            settingsManager = syncSettingsManager,
        )

        val triggerAutoSync = { syncManager.scheduleAutoSync() }
        repository.onLocalMutation = triggerAutoSync
        spanishRepository.onLocalMutation = triggerAutoSync
        appSettings.onScopeChanged = triggerAutoSync

        if (syncSettingsManager.currentConfig().isConfigured) {
            SyncWorker.updatePeriodicSchedule(
                this,
                enabled = syncSettingsManager.currentConfig().autoSyncEnabled,
            )
            syncManager.scheduleAutoSync(delayMs = 500L)
        }
    }
}
