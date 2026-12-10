package com.fossquiz.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.fossquiz.app.FossquizApp
import com.fossquiz.app.MainActivity
import com.fossquiz.app.R
import com.fossquiz.app.data.FlashcardProgressManager
import com.fossquiz.app.data.StreakInfo
import com.fossquiz.app.data.StreakManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class StreakWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return

        // Render immediately with cached info to avoid lag or blank state
        val cached = StreakManager.loadFromPrefs(context)
        for (id in appWidgetIds) {
            val views = buildViews(context, cached)
            appWidgetManager.updateAppWidget(id, views)
        }

        // Fetch fresh data in background and update
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? FossquizApp
                val sessions = app?.repository?.getAllSessions().orEmpty()
                val fresh = StreakManager.calculate(sessions)
                StreakManager.saveToPrefs(context, fresh)
                for (id in appWidgetIds) {
                    val views = buildViews(context, fresh)
                    appWidgetManager.updateAppWidget(id, views)
                }
            } catch (_: Exception) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_STREAK_CHANGED) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, StreakWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            if (appWidgetIds != null && appWidgetIds.isNotEmpty()) {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as? FossquizApp
                        val sessions = app?.repository?.getAllSessions().orEmpty()
                        val fresh = StreakManager.calculate(sessions)
                        StreakManager.saveToPrefs(context, fresh)
                        for (id in appWidgetIds) {
                            val views = buildViews(context, fresh)
                            appWidgetManager.updateAppWidget(id, views)
                        }
                    } catch (_: Exception) {
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_STREAK_CHANGED = "com.fossquiz.app.ACTION_STREAK_CHANGED"

        fun notifyStreakChanged(context: Context) {
            try {
                val intent = Intent(context, StreakWidgetProvider::class.java).apply {
                    action = ACTION_STREAK_CHANGED
                }
                context.sendBroadcast(intent)
            } catch (_: Exception) {
            }
        }

        fun buildViews(context: Context, info: StreakInfo): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_streak)

            views.setTextViewText(R.id.widget_streak_count, "🔥 ${info.currentStreak}")
            val dayLabel = if (info.currentStreak == 1) "DAY STREAK" else "DAYS STREAK"
            views.setTextViewText(R.id.widget_streak_label, dayLabel)

            if (info.studiedToday) {
                views.setTextViewText(R.id.widget_status_chip, "ACTIVE")
                views.setTextColor(R.id.widget_status_chip, ContextCompat.getColor(context, R.color.widget_forest))
                val cardsStudied = if (info.cardsToday > 0) " • ${info.cardsToday} cards" else ""
                views.setTextViewText(R.id.widget_footer_text, "Studied today$cardsStudied")
            } else {
                views.setTextViewText(R.id.widget_status_chip, "DUE TODAY")
                views.setTextColor(R.id.widget_status_chip, ContextCompat.getColor(context, R.color.widget_terracotta))
                val prompt = when {
                    info.currentStreak > 0 -> "Keep your streak going!"
                    info.bestStreak > 0 -> "Best: ${info.bestStreak}d \u2022 Start a new streak!"
                    else -> "Start a study streak today!"
                }
                views.setTextViewText(R.id.widget_footer_text, prompt)
            }

            // Click on widget root opens the app
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            // Resume button directly opens the last studied flashcard deck or main app
            val lastSetId = FlashcardProgressManager.getLastStudiedSetId(context)
            views.setTextViewText(
                R.id.widget_btn_resume,
                if (!lastSetId.isNullOrBlank()) "\u25B6 Resume" else "\u25B6 Study",
            )
            val resumeIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (!lastSetId.isNullOrBlank()) {
                    putExtra(MainActivity.EXTRA_DESTINATION, "flash/$lastSetId")
                }
            }
            val resumePendingIntent = PendingIntent.getActivity(
                context,
                1,
                resumeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_resume, resumePendingIntent)

            return views
        }
    }
}
