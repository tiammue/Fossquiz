package com.fossquiz.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DifficultWordsPolicyTest {
    @Test
    fun singleMissDoesNotFlagDifficult() {
        val stat = DifficultWordsPolicy.recordResult(
            existing = null,
            cardId = "c1",
            setId = "s1",
            correct = false,
            now = 1000L,
        )
        assertEquals(1, stat.failCount)
        assertEquals(0, stat.successCount)
        assertEquals(0, stat.consecutiveCorrect)
        assertFalse(stat.isDifficult)
        assertEquals(1000L, stat.lastFailedAt)
    }

    @Test
    fun repeatedMissesAutomaticallyFlagDifficult() {
        val afterFirst = DifficultWordsPolicy.recordResult(null, "c1", "s1", correct = false, now = 1000L)
        val afterSecond = DifficultWordsPolicy.recordResult(afterFirst, "c1", "s1", correct = false, now = 2000L)

        assertEquals(2, afterSecond.failCount)
        assertTrue(afterSecond.isDifficult)
        assertEquals(0, afterSecond.consecutiveCorrect)
        assertEquals(2000L, afterSecond.lastFailedAt)
    }

    @Test
    fun consecutiveCorrectAnswersGraduateDifficultWord() {
        var stat = DifficultWordsPolicy.recordResult(null, "c1", "s1", correct = false, now = 100L)
        stat = DifficultWordsPolicy.recordResult(stat, "c1", "s1", correct = false, now = 200L)
        assertTrue(stat.isDifficult)

        // First right answer: still difficult, streak = 1
        stat = DifficultWordsPolicy.recordResult(stat, "c1", "s1", correct = true, now = 300L)
        assertTrue(stat.isDifficult)
        assertEquals(1, stat.consecutiveCorrect)

        // Second right answer in a row: graduates!
        stat = DifficultWordsPolicy.recordResult(stat, "c1", "s1", correct = true, now = 400L)
        assertFalse(stat.isDifficult)
        assertEquals(2, stat.consecutiveCorrect)
        assertEquals(2, stat.successCount)
    }

    @Test
    fun missingResetsGraduationStreakAndReFlagsGraduatedWord() {
        var stat = DifficultWordsPolicy.recordResult(null, "c1", "s1", correct = false, now = 100L)
        stat = DifficultWordsPolicy.recordResult(stat, "c1", "s1", correct = false, now = 200L)
        stat = DifficultWordsPolicy.recordResult(stat, "c1", "s1", correct = true, now = 300L)
        // Miss breaks streak before graduating
        stat = DifficultWordsPolicy.recordResult(stat, "c1", "s1", correct = false, now = 400L)
        assertTrue(stat.isDifficult)
        assertEquals(0, stat.consecutiveCorrect)
        assertEquals(3, stat.failCount)

        // Graduate it
        stat = DifficultWordsPolicy.recordResult(stat, "c1", "s1", correct = true, now = 500L)
        stat = DifficultWordsPolicy.recordResult(stat, "c1", "s1", correct = true, now = 600L)
        assertFalse(stat.isDifficult)

        // Missing a previously graduated word re-flags it immediately
        stat = DifficultWordsPolicy.recordResult(stat, "c1", "s1", correct = false, now = 700L)
        assertTrue(stat.isDifficult)
        assertEquals(4, stat.failCount)
        assertEquals(0, stat.consecutiveCorrect)
    }

    @Test
    fun manualFlagAndUnflagWorks() {
        val flagged = DifficultWordsPolicy.setManualDifficult(null, "c1", "s1", difficult = true, now = 500L)
        assertTrue(flagged.isDifficult)
        assertEquals(0, flagged.consecutiveCorrect)

        val unflagged = DifficultWordsPolicy.setManualDifficult(flagged, "c1", "s1", difficult = false, now = 600L)
        assertFalse(unflagged.isDifficult)
    }
}
