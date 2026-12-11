package com.fossquiz.app.spanish

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class FsrsSchedulerTest {
    private val now = Instant.parse("2026-12-11T09:00:00Z")

    private fun freshState() = SrsState(
        algorithm = SrsAlgorithm.FSRS,
        stability = 0.0,
        difficulty = 5.0,
        dueDate = now.toString(),
        reps = 0,
        lapses = 0,
    )

    @Test
    fun initialRatingsProduceMonotonicIntervals() {
        val again = FsrsScheduler.schedule(freshState(), SrsRating.AGAIN, now = now)
        val hard = FsrsScheduler.schedule(freshState(), SrsRating.HARD, now = now)
        val good = FsrsScheduler.schedule(freshState(), SrsRating.GOOD, now = now)
        val easy = FsrsScheduler.schedule(freshState(), SrsRating.EASY, now = now)

        assertTrue(again.requeueInSession)
        assertFalse(hard.requeueInSession)
        assertFalse(good.requeueInSession)
        assertFalse(easy.requeueInSession)

        assertEquals(0.0, again.intervalDays, 0.001)
        assertTrue(hard.intervalDays >= 1.0)
        assertTrue(good.intervalDays >= hard.intervalDays)
        assertTrue(easy.intervalDays > good.intervalDays)
        assertEquals(1, again.nextState.lapses)
        assertEquals(0, good.nextState.lapses)
        assertEquals(1, good.nextState.reps)
    }

    @Test
    fun cognateReceivesHigherInitialStabilityThanNonCognate() {
        val regular = FsrsScheduler.schedule(freshState(), SrsRating.GOOD, now = now, isCognate = false)
        val cognate = FsrsScheduler.schedule(freshState(), SrsRating.GOOD, now = now, isCognate = true)

        assertTrue(
            "Cognate stability (${cognate.nextState.stability}) should exceed regular (${regular.nextState.stability})",
            cognate.nextState.stability > regular.nextState.stability,
        )
        assertEquals(ReviewStage.STAGE_2_CONTEXTUAL_CLOZE, FsrsScheduler.stageFor(cognate.nextState))
    }

    @Test
    fun fastTrackKnownCognateAdvancesDirectlyToStage2WithFourPlusDayInterval() {
        val result = FsrsScheduler.fastTrackKnownCognate(freshState(), now = now)
        assertFalse(result.requeueInSession)
        assertTrue("Interval must be >= 4 days, was ${result.intervalDays}", result.intervalDays >= 4.0)
        assertEquals(ReviewStage.STAGE_2_CONTEXTUAL_CLOZE, FsrsScheduler.stageFor(result.nextState))
        val daysUntilDue = Duration.between(now, Instant.parse(result.nextState.dueDate)).toDays()
        assertTrue("Due date should be 4+ days out, was $daysUntilDue", daysUntilDue >= 4L)
    }

    @Test
    fun stageProgressionFollowsStabilityAndReps() {
        assertEquals(ReviewStage.STAGE_1_ARTICLE_RECOGNITION, FsrsScheduler.stageFor(freshState()))

        val lowStability = SrsState(stability = 2.5, difficulty = 5.0, dueDate = now.toString(), reps = 1, lapses = 0)
        assertEquals(ReviewStage.STAGE_1_ARTICLE_RECOGNITION, FsrsScheduler.stageFor(lowStability))

        val mediumStability = SrsState(stability = 8.0, difficulty = 4.5, dueDate = now.toString(), reps = 1, lapses = 0)
        assertEquals(ReviewStage.STAGE_2_CONTEXTUAL_CLOZE, FsrsScheduler.stageFor(mediumStability))

        // First rep with very high stability still visits Stage 2 before Stage 3
        val singleRepHigh = SrsState(stability = 25.0, difficulty = 3.0, dueDate = now.toString(), reps = 1, lapses = 0)
        assertEquals(ReviewStage.STAGE_2_CONTEXTUAL_CLOZE, FsrsScheduler.stageFor(singleRepHigh))

        val highStability = SrsState(stability = 25.0, difficulty = 3.5, dueDate = now.toString(), reps = 2, lapses = 0)
        assertEquals(ReviewStage.STAGE_3_FREE_PRODUCTION, FsrsScheduler.stageFor(highStability))
    }

    @Test
    fun articleLapseForcesRequeueAndCapsInterval() {
        val existing = SrsState(
            stability = 10.0,
            difficulty = 5.0,
            dueDate = now.minusSeconds(86_400L).toString(),
            reps = 2,
            lapses = 0,
        )
        val result = FsrsScheduler.schedule(
            current = existing,
            rating = SrsRating.GOOD,
            now = now,
            articleLapse = true,
        )
        assertTrue(result.requeueInSession)
        assertEquals(1, result.nextState.lapses)
        assertTrue(result.intervalDays <= 1.0)
        assertTrue(result.nextState.stability < existing.stability)
    }

    @Test
    fun reviewLapseOnAgainReducesStabilityAndIncrementsLapses() {
        val existing = SrsState(
            stability = 18.0,
            difficulty = 5.0,
            dueDate = now.minusSeconds(2 * 86_400L).toString(),
            reps = 3,
            lapses = 0,
        )
        val lapsed = FsrsScheduler.schedule(existing, SrsRating.AGAIN, now = now)
        assertTrue(lapsed.requeueInSession)
        assertEquals(1, lapsed.nextState.lapses)
        assertTrue(lapsed.nextState.stability < existing.stability)
        assertEquals("<10m", lapsed.intervalLabel)
    }
}
