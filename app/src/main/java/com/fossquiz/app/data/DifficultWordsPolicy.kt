package com.fossquiz.app.data

object DifficultWordsPolicy {
    /** Number of total misses before a word is automatically added to Difficult Words. */
    const val FAIL_THRESHOLD = 2

    /** Consecutive correct answers required to graduate a word out of Difficult Words. */
    const val GRADUATION_STREAK = 2

    fun recordResult(
        existing: CardStatEntity?,
        cardId: String,
        setId: String,
        correct: Boolean,
        now: Long = System.currentTimeMillis(),
    ): CardStatEntity {
        val current = existing ?: CardStatEntity(cardId = cardId, setId = setId)
        return if (correct) {
            val nextConsecutive = current.consecutiveCorrect + 1
            val stillDifficult = if (current.isDifficult) {
                nextConsecutive < GRADUATION_STREAK
            } else {
                false
            }
            current.copy(
                setId = setId,
                successCount = current.successCount + 1,
                consecutiveCorrect = nextConsecutive,
                isDifficult = stillDifficult,
                lastStudiedAt = now,
                updatedAt = now,
            )
        } else {
            val nextFails = current.failCount + 1
            val nowDifficult = current.isDifficult || nextFails >= FAIL_THRESHOLD
            current.copy(
                setId = setId,
                failCount = nextFails,
                consecutiveCorrect = 0,
                isDifficult = nowDifficult,
                lastFailedAt = now,
                lastStudiedAt = now,
                updatedAt = now,
            )
        }
    }

    fun setManualDifficult(
        existing: CardStatEntity?,
        cardId: String,
        setId: String,
        difficult: Boolean,
        now: Long = System.currentTimeMillis(),
    ): CardStatEntity {
        val current = existing ?: CardStatEntity(cardId = cardId, setId = setId)
        return current.copy(
            setId = setId,
            isDifficult = difficult,
            consecutiveCorrect = if (difficult) 0 else current.consecutiveCorrect,
            lastFailedAt = if (difficult && current.lastFailedAt == 0L) now else current.lastFailedAt,
            lastStudiedAt = now,
            updatedAt = now,
        )
    }
}
