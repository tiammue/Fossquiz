package com.fossquiz.app.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fossquiz.app.FossquizApp
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager worker that syncs Fossquiz data once network connectivity is available,
 * ensuring offline edits made on a flight or train sync automatically even after the app is closed.
 */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FossquizApp ?: return Result.success()
        val cfg = app.syncSettingsManager.currentConfig()
        if (!cfg.isConfigured || !cfg.autoSyncEnabled) {
            return Result.success()
        }
        val outcome = app.syncManager.syncNow(forceFull = false)
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        private const val UNIQUE_ONE_TIME = "fossquiz_sync_when_online"
        private const val UNIQUE_PERIODIC = "fossquiz_sync_periodic"

        private val connectedConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun enqueueWhenConnected(context: Context) {
            runCatching {
                val request = OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(connectedConstraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    UNIQUE_ONE_TIME,
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
            }
        }

        fun updatePeriodicSchedule(context: Context, enabled: Boolean) {
            runCatching {
                val wm = WorkManager.getInstance(context.applicationContext)
                if (!enabled) {
                    wm.cancelUniqueWork(UNIQUE_PERIODIC)
                    wm.cancelUniqueWork(UNIQUE_ONE_TIME)
                } else {
                    val periodic = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
                        .setConstraints(connectedConstraints)
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                        .build()
                    wm.enqueueUniquePeriodicWork(
                        UNIQUE_PERIODIC,
                        ExistingPeriodicWorkPolicy.KEEP,
                        periodic,
                    )
                }
            }
        }
    }
}
