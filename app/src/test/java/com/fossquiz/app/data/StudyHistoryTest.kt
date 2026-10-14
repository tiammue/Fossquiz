package com.fossquiz.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class StudyHistoryTest {
    @Test
    fun createSessionCalculatesCorrectMetrics() {
        val total = 20
        val correct = 17
        val pct = (correct * 100) / total

        val session = StudySessionEntity(
            id = UUID.randomUUID().toString(),
            setId = "set-1",
            setTitle = "Spanish Basics",
            mode = "flashcards",
            correctCount = correct,
            totalCount = total,
            scorePercent = pct,
            timestamp = System.currentTimeMillis(),
        )

        assertEquals(17, session.correctCount)
        assertEquals(20, session.totalCount)
        assertEquals(85, session.scorePercent)
        assertEquals("flashcards", session.mode)
    }

    @Test
    fun scorePercentageHandlesZeroGracefully() {
        val total = 0
        val correct = 0
        val pct = if (total > 0) (correct * 100) / total else 0

        val session = StudySessionEntity(
            id = "test-empty",
            setId = "set-empty",
            setTitle = "Empty Set",
            mode = "test",
            correctCount = correct,
            totalCount = total,
            scorePercent = pct,
            timestamp = 1000L,
        )

        assertEquals(0, session.scorePercent)
    }

    @Test
    fun streakManagerEmptySessions() {
        val streak = StreakManager.calculate(emptyList())
        assertEquals(0, streak.currentStreak)
        assertEquals(0, streak.bestStreak)
        assertFalse(streak.studiedToday)
        assertEquals(0, streak.cardsToday)
        assertEquals(0, streak.totalSessions)
    }

    @Test
    fun streakManagerConsecutiveDays() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val twoDaysAgo = today.minusDays(2)

        val sessions = listOf(
            StudySessionEntity(
                id = "1", setId = "s1", setTitle = "Set 1", mode = "flashcards",
                correctCount = 5, totalCount = 10, scorePercent = 50,
                timestamp = today.atStartOfDay(zone).toInstant().toEpochMilli() + 3600_000,
            ),
            StudySessionEntity(
                id = "2", setId = "s1", setTitle = "Set 1", mode = "flashcards",
                correctCount = 8, totalCount = 10, scorePercent = 80,
                timestamp = yesterday.atStartOfDay(zone).toInstant().toEpochMilli() + 3600_000,
            ),
            StudySessionEntity(
                id = "3", setId = "s1", setTitle = "Set 1", mode = "test",
                correctCount = 10, totalCount = 10, scorePercent = 100,
                timestamp = twoDaysAgo.atStartOfDay(zone).toInstant().toEpochMilli() + 3600_000,
            )
        )

        val streak = StreakManager.calculate(sessions)
        assertEquals(3, streak.currentStreak)
        assertEquals(3, streak.bestStreak)
        assertTrue(streak.studiedToday)
        assertEquals(10, streak.cardsToday)
        assertEquals(3, streak.totalSessions)
    }

    @Test
    fun streakManagerActiveStreakFromYesterday() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)

        val sessions = listOf(
            StudySessionEntity(
                id = "1", setId = "s1", setTitle = "Set 1", mode = "flashcards",
                correctCount = 10, totalCount = 12, scorePercent = 83,
                timestamp = yesterday.atStartOfDay(zone).toInstant().toEpochMilli() + 3600_000,
            )
        )

        val streak = StreakManager.calculate(sessions)
        assertEquals(1, streak.currentStreak)
        assertFalse(streak.studiedToday)
        assertEquals(0, streak.cardsToday)
    }
}
