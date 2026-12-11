package com.fossquiz.app.spanish

import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.StudySessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID

class SpanishVocabRepository(
    private val dao: SpanishVocabDao,
    private val studyRepository: StudyRepository,
) {
    fun observeItems(): Flow<List<VocabItem>> =
        dao.observeAll().map { rows -> rows.map { it.toVocabItem() } }

    suspend fun getItems(): List<VocabItem> =
        dao.getAll().map { it.toVocabItem() }

    suspend fun ensureSeeded(now: Instant = Instant.now()) {
        if (dao.count() == 0) {
            val seed = SpanishSeedData.defaultItems(now)
            dao.upsertAll(seed.map { SpanishVocabEntity.fromVocabItem(it) })
        }
    }

    suspend fun recordReview(
        item: VocabItem,
        rating: SrsRating,
        articleLapse: Boolean = false,
        now: Instant = Instant.now(),
    ): Pair<VocabItem, ScheduleResult> {
        val result = FsrsScheduler.schedule(
            current = item.srsState,
            rating = rating,
            now = now,
            isCognate = item.isCognate,
            articleLapse = articleLapse,
        )
        val updated = item.copy(srsState = result.nextState)
        dao.upsert(SpanishVocabEntity.fromVocabItem(updated))
        return updated to result
    }

    suspend fun fastTrackCognate(
        item: VocabItem,
        now: Instant = Instant.now(),
    ): Pair<VocabItem, ScheduleResult> {
        val result = FsrsScheduler.fastTrackKnownCognate(item.srsState, now = now)
        val updated = item.copy(srsState = result.nextState)
        dao.upsert(SpanishVocabEntity.fromVocabItem(updated))
        return updated to result
    }

    suspend fun resetDeckProgress(now: Instant = Instant.now()) {
        val fresh = SpanishSeedData.defaultItems(now)
        dao.clearAll()
        dao.upsertAll(fresh.map { SpanishVocabEntity.fromVocabItem(it) })
    }

    suspend fun logCompletedSession(
        correctCount: Int,
        totalCount: Int,
        durationSeconds: Long,
    ) {
        if (totalCount <= 0) return
        val pct = ((correctCount * 100) / totalCount).coerceIn(0, 100)
        studyRepository.logSession(
            StudySessionEntity(
                id = UUID.randomUUID().toString(),
                setId = SPANISH_SRS_SET_ID,
                setTitle = "Spanish SRS (DE \u2192 ES)",
                mode = "spanish_srs",
                correctCount = correctCount,
                totalCount = totalCount,
                scorePercent = pct,
                timestamp = System.currentTimeMillis(),
                durationSeconds = durationSeconds,
            ),
        )
    }

    companion object {
        const val SPANISH_SRS_SET_ID = "spanish-srs-core"
    }
}
