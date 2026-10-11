package com.fossquiz.app

import android.app.Application
import com.fossquiz.app.data.AppDatabase
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.update.UpdateChecker

class FossquizApp : Application() {
    lateinit var repository: StudyRepository
        private set
    lateinit var updateChecker: UpdateChecker
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.create(this)
        repository = StudyRepository(database, database.studyDao(), this)
        updateChecker = UpdateChecker(this)
    }
}
