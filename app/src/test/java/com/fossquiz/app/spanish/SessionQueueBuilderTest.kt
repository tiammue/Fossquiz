package com.fossquiz.app.spanish

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SessionQueueBuilderTest {
    private val now = Instant.parse("2026-12-11T09:00:00Z")

    @Test
    fun unseenCardsAreSortedByFrequencyRankAscendingAndCapped() {
        val seed = SpanishSeedData.defaultItems(now)
        val plan = SessionQueueBuilder.buildDailySession(
            allItems = seed.shuffled(),
            now = now,
            config = SessionConfig(maxDueCards = 20, maxNewCards = 8),
        )
        assertEquals(0, plan.dueCards.size)
        assertEquals(8, plan.newCards.size)
        assertEquals(seed.size, plan.totalNewAvailable)

        val ranks = plan.newCards.map { it.frequencyRank }
        assertEquals(ranks.sorted(), ranks)
        assertEquals(seed.minOf { it.frequencyRank }, ranks.first())
    }

    @Test
    fun dueCardsAreOrderedMostOverdueFirstAndRespectSessionCap() {
        val base = SpanishSeedData.defaultItems(now)
        val items = (0 until 25).map { idx ->
            val template = base[idx % base.size]
            template.copy(
                id = "due-$idx",
                frequencyRank = idx + 1,
                srsState = SrsState(
                    stability = 5.0,
                    difficulty = 5.0,
                    dueDate = now.minusSeconds((25L - idx) * 3600L).toString(),
                    reps = 2,
                    lapses = 0,
                ),
            )
        }

        val plan = SessionQueueBuilder.buildDailySession(
            allItems = items.reversed(),
            now = now,
            config = SessionConfig(maxDueCards = 20, maxNewCards = 8),
        )
        assertEquals(20, plan.dueCards.size)
        assertEquals(25, plan.totalDueAvailable)
        // Oldest due card ("due-0") must appear first
        assertEquals("due-0", plan.dueCards.first().id)
        assertEquals("due-19", plan.dueCards.last().id)
    }

    @Test
    fun requeueInSessionInsertsLapsedItemAheadInQueue() {
        val queue = mutableListOf("a", "b", "c", "d", "e")
        SessionQueueBuilder.requeueInSession(queue, currentIndex = 0, item = "a-retry", offset = 3)
        assertEquals(listOf("a", "b", "c", "d", "a-retry", "e"), queue)

        val shortQueue = mutableListOf("x", "y")
        SessionQueueBuilder.requeueInSession(shortQueue, currentIndex = 0, item = "x-retry", offset = 3)
        assertTrue(shortQueue.last() == "x-retry")
    }
}
