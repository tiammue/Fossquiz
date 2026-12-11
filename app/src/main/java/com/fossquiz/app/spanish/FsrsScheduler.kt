package com.fossquiz.app.spanish

import java.time.Duration
import java.time.Instant
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class ScheduleResult(
    val nextState: SrsState,
    val intervalDays: Double,
    val intervalLabel: String,
    val requeueInSession: Boolean,
)

/**
 * Clean FSRS-4.5 Spaced Repetition Scheduler with Spanish-for-German cognate fast-tracking
 * and 3-stage stability progression:
 * - Stage 1 (Article + Meaning Recognition): reps == 0 or stability < 4.0 days
 * - Stage 2 (Contextual Cloze Recall): reps >= 1 and 4.0 <= stability < 21.0 days (or reps == 1 and stability >= 4.0)
 * - Stage 3 (Production / Free Recall): reps >= 2 and stability >= 21.0 days
 */
object FsrsScheduler {
    // FSRS-4.5 default parameter vector (w0..w18)
    private val w = doubleArrayOf(
        0.40255, // w0: initial stability for Again
        1.18385, // w1: initial stability for Hard
        3.17300, // w2: initial stability for Good
        15.69105, // w3: initial stability for Easy
        7.19490, // w4: initial difficulty intercept
        0.53450, // w5: initial difficulty slope
        1.46040, // w6: difficulty delta per grade step
        0.00460, // w7: mean reversion weight
        1.54575, // w8: stability recall multiplier exponent
        0.11920, // w9: stability decay power
        1.01925, // w10: retrievability recall factor
        1.93950, // w11: lapse stability multiplier
        0.11000, // w12: lapse difficulty power
        0.29605, // w13: lapse stability power
        2.26980, // w14: lapse retrievability exponent
        0.23150, // w15: hard penalty
        2.98980, // w16: easy bonus
        0.51655, // w17: short-term stability weight
        0.66210, // w18: short-term offset
    )

    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0
    private const val REQUEST_RETENTION = 0.9
    private const val SECONDS_PER_DAY = 86_400.0
    private const val MAX_INTERVAL_DAYS = 3650.0

    const val STAGE_2_MIN_STABILITY = 4.0
    const val STAGE_3_MIN_STABILITY = 21.0
    const val COGNATE_INITIAL_BOOST = 1.45
    const val COGNATE_FAST_TRACK_DAYS = 5.0

    fun stageFor(state: SrsState): ReviewStage = when {
        state.reps <= 0 || state.stability < STAGE_2_MIN_STABILITY -> ReviewStage.STAGE_1_ARTICLE_RECOGNITION
        state.reps >= 2 && state.stability >= STAGE_3_MIN_STABILITY -> ReviewStage.STAGE_3_FREE_PRODUCTION
        else -> ReviewStage.STAGE_2_CONTEXTUAL_CLOZE
    }

    fun isDue(state: SrsState, now: Instant = Instant.now()): Boolean {
        if (state.reps <= 0) return false
        val due = runCatching { Instant.parse(state.dueDate) }.getOrNull() ?: return true
        return !due.isAfter(now)
    }

    /**
     * Computes current retrievability R(t, S) using FSRS power forgetting curve.
     */
    fun retrievability(elapsedDays: Double, stability: Double): Double {
        if (stability <= 0.0) return 0.0
        val safeElapsed = max(0.0, elapsedDays)
        return (1.0 + FACTOR * safeElapsed / stability).pow(DECAY)
    }

    /**
     * Schedules the next FSRS state for a given rating.
     * For unseen cognates, applies a moderate initial stability boost on Hard/Good/Easy
     * so transparent German/English cognates advance faster.
     */
    fun schedule(
        current: SrsState,
        rating: SrsRating,
        now: Instant = Instant.now(),
        isCognate: Boolean = false,
        articleLapse: Boolean = false,
    ): ScheduleResult {
        val effectiveRating = if (articleLapse && (rating == SrsRating.GOOD || rating == SrsRating.EASY)) {
            SrsRating.HARD
        } else {
            rating
        }

        val isNew = current.reps <= 0 || current.stability <= 0.0
        val nextDifficulty: Double
        val nextStability: Double
        val nextReps: Int
        val nextLapses: Int

        if (isNew) {
            val baseStability = initialStability(effectiveRating)
            val cognateMultiplier = if (isCognate && effectiveRating != SrsRating.AGAIN && !articleLapse) {
                COGNATE_INITIAL_BOOST
            } else {
                1.0
            }
            nextStability = clampStability(baseStability * cognateMultiplier)
            nextDifficulty = clampDifficulty(
                initialDifficulty(effectiveRating) - if (isCognate && effectiveRating != SrsRating.AGAIN) 0.4 else 0.0,
            )
            nextReps = if (effectiveRating == SrsRating.AGAIN) 0 else 1
            nextLapses = current.lapses + if (effectiveRating == SrsRating.AGAIN || articleLapse) 1 else 0
        } else {
            val dueInstant = runCatching { Instant.parse(current.dueDate) }.getOrDefault(now)
            val scheduledInterval = max(1.0, intervalDaysFromStability(current.stability))
            val overdueDays = Duration.between(dueInstant, now).seconds / SECONDS_PER_DAY
            val elapsedDays = max(0.0, scheduledInterval + overdueDays)
            val r = retrievability(elapsedDays, current.stability)

            nextDifficulty = nextDifficulty(current.difficulty, effectiveRating)
            if (effectiveRating == SrsRating.AGAIN) {
                nextStability = clampStability(postLapseStability(nextDifficulty, current.stability, r))
                nextReps = current.reps
                nextLapses = current.lapses + 1
            } else {
                val recallStability = postRecallStability(nextDifficulty, current.stability, r, effectiveRating)
                nextStability = clampStability(
                    if (articleLapse) min(recallStability, max(current.stability * 0.85, 1.0)) else recallStability,
                )
                nextReps = current.reps + 1
                nextLapses = current.lapses + if (articleLapse) 1 else 0
            }
        }

        val intervalDays = computeIntervalDays(
            previousStability = current.stability,
            nextStability = nextStability,
            rating = effectiveRating,
            isNew = isNew,
            articleLapse = articleLapse,
        )

        val nextDue = if (effectiveRating == SrsRating.AGAIN) {
            // Re-learn within the same session (10 minutes)
            now.plusSeconds(10 * 60L)
        } else {
            val seconds = max(3600L, (intervalDays * SECONDS_PER_DAY).roundToLong())
            now.plusSeconds(seconds)
        }

        val nextState = SrsState(
            algorithm = SrsAlgorithm.FSRS,
            stability = round2(nextStability),
            difficulty = round2(nextDifficulty),
            dueDate = nextDue.toString(),
            reps = nextReps,
            lapses = nextLapses,
        )

        return ScheduleResult(
            nextState = nextState,
            intervalDays = intervalDays,
            intervalLabel = formatInterval(intervalDays, isAgain = effectiveRating == SrsRating.AGAIN),
            requeueInSession = effectiveRating == SrsRating.AGAIN || articleLapse,
        )
    }

    /**
     * "Too Easy / Known Cognate" fast-track:
     * Immediately promotes a transparent cognate into Stage 2 with a 5-day (4+ day) interval
     * so learners don't waste time drilling obvious German/English cognates.
     */
    fun fastTrackKnownCognate(
        current: SrsState,
        now: Instant = Instant.now(),
    ): ScheduleResult {
        val promotedStability = max(current.stability, COGNATE_FAST_TRACK_DAYS)
        val promotedDifficulty = clampDifficulty(min(current.difficulty, 3.0))
        val intervalDays = max(COGNATE_FAST_TRACK_DAYS, intervalDaysFromStability(promotedStability))
        val nextDue = now.plusSeconds((intervalDays * SECONDS_PER_DAY).roundToLong())

        val nextState = SrsState(
            algorithm = SrsAlgorithm.FSRS,
            stability = round2(promotedStability),
            difficulty = round2(promotedDifficulty),
            dueDate = nextDue.toString(),
            reps = max(1, current.reps + 1),
            lapses = current.lapses,
        )
        return ScheduleResult(
            nextState = nextState,
            intervalDays = intervalDays,
            intervalLabel = formatInterval(intervalDays, isAgain = false),
            requeueInSession = false,
        )
    }

    fun previewIntervals(
        item: VocabItem,
        now: Instant = Instant.now(),
        articleLapse: Boolean = false,
    ): Map<SrsRating, String> {
        return SrsRating.entries.associateWith { rating ->
            schedule(
                current = item.srsState,
                rating = rating,
                now = now,
                isCognate = item.isCognate,
                articleLapse = articleLapse,
            ).intervalLabel
        }
    }

    private fun initialStability(rating: SrsRating): Double = when (rating) {
        SrsRating.AGAIN -> w[0]
        SrsRating.HARD -> w[1]
        SrsRating.GOOD -> w[2]
        SrsRating.EASY -> w[3]
    }

    private fun initialDifficulty(rating: SrsRating): Double {
        val g = rating.value.toDouble()
        return w[4] - exp(w[5] * (g - 1.0)) + 1.0
    }

    private fun nextDifficulty(currentD: Double, rating: SrsRating): Double {
        val g = rating.value.toDouble()
        val d0Good = initialDifficulty(SrsRating.GOOD)
        val delta = -w[6] * (g - 3.0)
        val damped = currentD + delta * ((10.0 - currentD) / 9.0)
        val reverted = w[7] * d0Good + (1.0 - w[7]) * damped
        return clampDifficulty(reverted)
    }

    private fun postRecallStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double,
        rating: SrsRating,
    ): Double {
        val hardPenalty = if (rating == SrsRating.HARD) w[15] else 1.0
        val easyBonus = if (rating == SrsRating.EASY) w[16] else 1.0
        val factor = exp(w[8]) *
            (11.0 - difficulty) *
            stability.pow(-w[9]) *
            (exp(w[10] * (1.0 - retrievability)) - 1.0) *
            hardPenalty *
            easyBonus
        return max(stability + 0.1, stability * (factor + 1.0))
    }

    private fun postLapseStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double,
    ): Double {
        val raw = w[11] *
            difficulty.pow(-w[12]) *
            ((stability + 1.0).pow(w[13]) - 1.0) *
            exp(w[14] * (1.0 - retrievability))
        return min(raw, stability)
    }

    private fun intervalDaysFromStability(stability: Double): Double {
        val raw = (stability / FACTOR) * (REQUEST_RETENTION.pow(1.0 / DECAY) - 1.0)
        return raw.coerceIn(1.0, MAX_INTERVAL_DAYS)
    }

    private fun computeIntervalDays(
        previousStability: Double,
        nextStability: Double,
        rating: SrsRating,
        isNew: Boolean,
        articleLapse: Boolean,
    ): Double {
        if (rating == SrsRating.AGAIN) return 0.0
        val baseDays = intervalDaysFromStability(nextStability).roundToInt().toDouble().coerceAtLeast(1.0)
        if (articleLapse) {
            return min(baseDays, 1.0)
        }
        return when (rating) {
            SrsRating.HARD -> if (isNew) max(1.0, baseDays) else max(1.0, min(baseDays, max(1.0, previousStability * 1.2).roundToInt().toDouble()))
            SrsRating.GOOD -> max(1.0, baseDays)
            SrsRating.EASY -> max(baseDays, (intervalDaysFromStability(max(nextStability, previousStability)) + 1.0).roundToInt().toDouble())
            SrsRating.AGAIN -> 0.0
        }.coerceAtMost(MAX_INTERVAL_DAYS)
    }

    private fun clampDifficulty(d: Double): Double = d.coerceIn(1.0, 10.0)

    private fun clampStability(s: Double): Double = s.coerceIn(0.1, MAX_INTERVAL_DAYS)

    private fun round2(v: Double): Double = (v * 100.0).roundToLong() / 100.0

    fun formatInterval(intervalDays: Double, isAgain: Boolean): String {
        if (isAgain || intervalDays <= 0.0) return "<10m"
        val rounded = intervalDays.roundToInt().coerceAtLeast(1)
        return when {
            rounded < 30 -> "${rounded}d"
            rounded < 365 -> "${(rounded / 30.0 * 10).roundToInt() / 10.0}mo".replace(".0mo", "mo")
            else -> "${(rounded / 365.0 * 10).roundToInt() / 10.0}y".replace(".0y", "y")
        }
    }
}
