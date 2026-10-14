package com.fossquiz.app.data

import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class StreakInfo(
    val currentStreak: Int,
    val bestStreak: Int,
    val studiedToday: Boolean,
    val totalSessions: Int,
    val cardsToday: Int,
)

object StreakManager {
    private const val PREFS_NAME = "fossquiz_streak"
    private const val KEY_CURRENT = "current_streak"
    private const val KEY_BEST = "best_streak"
    private const val KEY_STUDIED_TODAY = "studied_today"
    private const val KEY_CARDS_TODAY = "cards_today"
    private const val KEY_TOTAL_SESSIONS = "total_sessions"

    fun calculate(sessions: List<StudySessionEntity>): StreakInfo {
        if (sessions.isEmpty()) {
            return StreakInfo(
                currentStreak = 0,
                bestStreak = 0,
                studiedToday = false,
                totalSessions = 0,
                cardsToday = 0,
            )
        }

        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()

        val dateGroups = sessions.groupBy {
            Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate()
        }
        val dates = dateGroups.keys

        val studiedToday = dates.contains(today)
        val cardsToday = dateGroups[today]?.sumOf { it.totalCount } ?: 0

        // Current streak
        var currentStreak = 0
        var checkDate = if (studiedToday) today else today.minusDays(1)
        while (dates.contains(checkDate)) {
            currentStreak++
            checkDate = checkDate.minusDays(1)
        }

        // Best streak
        val sortedDates = dates.sorted()
        var bestStreak = 0
        var tempStreak = 0
        var prevDate: LocalDate? = null

        for (d in sortedDates) {
            if (prevDate == null || prevDate.plusDays(1) == d) {
                tempStreak++
            } else {
                tempStreak = 1
            }
            if (tempStreak > bestStreak) {
                bestStreak = tempStreak
            }
            prevDate = d
        }

        return StreakInfo(
            currentStreak = currentStreak,
            bestStreak = maxOf(currentStreak, bestStreak),
            studiedToday = studiedToday,
            totalSessions = sessions.size,
            cardsToday = cardsToday,
        )
    }

    fun saveToPrefs(context: Context, info: StreakInfo) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_CURRENT, info.currentStreak)
            .putInt(KEY_BEST, info.bestStreak)
            .putBoolean(KEY_STUDIED_TODAY, info.studiedToday)
            .putInt(KEY_CARDS_TODAY, info.cardsToday)
            .putInt(KEY_TOTAL_SESSIONS, info.totalSessions)
            .apply()
    }

    fun loadFromPrefs(context: Context): StreakInfo {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return StreakInfo(
            currentStreak = prefs.getInt(KEY_CURRENT, 0),
            bestStreak = prefs.getInt(KEY_BEST, 0),
            studiedToday = prefs.getBoolean(KEY_STUDIED_TODAY, false),
            totalSessions = prefs.getInt(KEY_TOTAL_SESSIONS, 0),
            cardsToday = prefs.getInt(KEY_CARDS_TODAY, 0),
        )
    }
}
