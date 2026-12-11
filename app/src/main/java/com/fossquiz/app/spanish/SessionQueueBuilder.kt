package com.fossquiz.app.spanish

import java.time.Instant

data class SessionConfig(
    val maxDueCards: Int = 20,
    val maxNewCards: Int = 8,
)

data class DailySessionPlan(
    val dueCards: List<VocabItem>,
    val newCards: List<VocabItem>,
    val totalDueAvailable: Int,
    val totalNewAvailable: Int,
    val isPracticeAhead: Boolean = false,
) {
    val queue: List<VocabItem> = dueCards + newCards
    val totalSessionCards: Int = queue.size
}

/**
 * Builds capped daily review sessions (~15–20 due + ~5–10 new cards, ~10–15 min)
 * while enforcing:
 * - Due cards sorted by earliest dueDate (most overdue first)
 * - Unseen cards sorted by frequencyRank ascending so high-utility words appear first
 */
object SessionQueueBuilder {

    fun buildDailySession(
        allItems: List<VocabItem>,
        now: Instant = Instant.now(),
        config: SessionConfig = SessionConfig(),
    ): DailySessionPlan {
        val dueAll = allItems
            .filter { FsrsScheduler.isDue(it.srsState, now) }
            .sortedWith(
                compareBy<VocabItem> { parseDueOrEpoch(it.srsState.dueDate) }
                    .thenBy { it.frequencyRank },
            )

        val newAll = allItems
            .filter { it.srsState.reps <= 0 }
            .sortedBy { it.frequencyRank }

        val cappedDue = dueAll.take(config.maxDueCards.coerceAtLeast(0))
        val cappedNew = newAll.take(config.maxNewCards.coerceAtLeast(0))

        return DailySessionPlan(
            dueCards = cappedDue,
            newCards = cappedNew,
            totalDueAvailable = dueAll.size,
            totalNewAvailable = newAll.size,
            isPracticeAhead = false,
        )
    }

    /**
     * Builds an optional practice-ahead session when all daily due and new cards are done,
     * pulling upcoming items ordered by soonest dueDate.
     */
    fun buildPracticeAheadSession(
        allItems: List<VocabItem>,
        limit: Int = 10,
    ): DailySessionPlan {
        val upcoming = allItems
            .sortedWith(
                compareBy<VocabItem> { parseDueOrEpoch(it.srsState.dueDate) }
                    .thenBy { it.frequencyRank },
            )
            .take(limit.coerceAtLeast(1))

        return DailySessionPlan(
            dueCards = upcoming,
            newCards = emptyList(),
            totalDueAvailable = 0,
            totalNewAvailable = 0,
            isPracticeAhead = true,
        )
    }

    /**
     * Re-inserts a lapsed item a few slots ahead in the current session queue
     * so the learner actively retrieves it again before the session ends.
     */
    fun <T> requeueInSession(
        queue: MutableList<T>,
        currentIndex: Int,
        item: T,
        offset: Int = 3,
    ) {
        val insertAt = (currentIndex + 1 + offset).coerceAtMost(queue.size)
        queue.add(insertAt, item)
    }

    private fun parseDueOrEpoch(iso: String): Instant =
        runCatching { Instant.parse(iso) }.getOrDefault(Instant.EPOCH)
}
