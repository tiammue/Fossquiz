package com.fossquiz.app.spanish

import com.fossquiz.app.data.AppSettings
import com.fossquiz.app.data.DailyStudyScope
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.StudySessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID

data class ScopedVocabSnapshot(
    val scope: DailyStudyScope,
    val resolvedScope: ResolvedStudyScope,
    val items: List<VocabItem>,
    val dailyPlan: DailySessionPlan,
)

class SpanishVocabRepository(
    private val dao: SpanishVocabDao,
    private val studyRepository: StudyRepository,
    private val appSettings: AppSettings,
) {
    @Volatile
    var onLocalMutation: (() -> Unit)? = null
    fun observeItems(): Flow<List<VocabItem>> =
        dao.observeAll().map { rows -> rows.map { it.toVocabItem() } }

    fun observeScopedSnapshot(
        config: SessionConfig = SessionConfig(maxDueCards = 20, maxNewCards = 8),
    ): Flow<ScopedVocabSnapshot> {
        return combine(
            dao.observeAll(),
            studyRepository.observeLibrary(),
            appSettings.dailyStudyScope,
        ) { daoRows, librarySets, scope ->
            val now = Instant.now()
            val resolved = UnitStudyScopeHelper.resolve(librarySets, scope)
            val persistedStates = daoRows.associate { row ->
                row.id to row.toVocabItem().srsState
            }

            val unitItems = UnitCardAdapter.adaptUnits(
                includedUnits = resolved.includedUnits,
                existingStates = persistedStates,
                now = now,
            )

            val starterItems = if (resolved.includeStarterDeck) {
                daoRows
                    .filter { it.sourceSetId == null }
                    .map { it.toVocabItem() }
            } else {
                emptyList()
            }

            val combined = unitItems + starterItems
            val plan = SessionQueueBuilder.buildDailySession(
                allItems = combined,
                now = now,
                config = config,
            )

            ScopedVocabSnapshot(
                scope = scope,
                resolvedScope = resolved,
                items = combined,
                dailyPlan = plan,
            )
        }
    }

    suspend fun getScopedSnapshot(
        config: SessionConfig = SessionConfig(maxDueCards = 20, maxNewCards = 8),
    ): ScopedVocabSnapshot {
        ensureSeeded()
        return observeScopedSnapshot(config).first()
    }

    suspend fun getItems(): List<VocabItem> =
        dao.getAll().map { it.toVocabItem() }

    suspend fun ensureSeeded(now: Instant = Instant.now()) {
        val existingStarterCount = dao.getAll().count { it.sourceSetId == null }
        if (existingStarterCount == 0) {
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
        dao.upsert(SpanishVocabEntity.fromVocabItem(updated, updatedAt = now.toEpochMilli()))
        onLocalMutation?.invoke()
        return updated to result
    }

    suspend fun fastTrackCognate(
        item: VocabItem,
        now: Instant = Instant.now(),
    ): Pair<VocabItem, ScheduleResult> {
        val result = FsrsScheduler.fastTrackKnownCognate(item.srsState, now = now)
        val updated = item.copy(srsState = result.nextState)
        dao.upsert(SpanishVocabEntity.fromVocabItem(updated, updatedAt = now.toEpochMilli()))
        onLocalMutation?.invoke()
        return updated to result
    }

    suspend fun resetDeckProgress(now: Instant = Instant.now()) {
        val stamp = now.toEpochMilli()
        val fresh = SpanishSeedData.defaultItems(now)
        val freshIds = fresh.map { it.id }.toSet()
        val removedIds = dao.getAll().map { it.id }.filter { it !in freshIds }
        studyRepository.recordSpanishVocabTombstones(removedIds, stamp)
        studyRepository.clearSpanishVocabTombstones(freshIds.toList())
        dao.clearAll()
        dao.upsertAll(fresh.map { SpanishVocabEntity.fromVocabItem(it, updatedAt = stamp) })
        onLocalMutation?.invoke()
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
