package com.fossquiz.app

import android.app.Application
import com.fossquiz.app.ai.AiClient
import com.fossquiz.app.ai.AiSettingsManager
import com.fossquiz.app.data.AppDatabase
import com.fossquiz.app.data.AppSettings
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.spanish.SpanishVocabRepository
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

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.create(this)
        appSettings = AppSettings(this)
        repository = StudyRepository(database, database.studyDao(), this)
        spanishRepository = SpanishVocabRepository(database.spanishVocabDao(), repository, appSettings)
        updateChecker = UpdateChecker(this)
        aiSettingsManager = AiSettingsManager(this)
        aiClient = AiClient()
    }
}
