package com.fossquiz.app.spanish

import com.fossquiz.app.data.DailyStudyScope
import com.fossquiz.app.data.LibrarySet
import com.fossquiz.app.data.StudyScopeMode

data class ResolvedStudyScope(
    val orderedUnits: List<LibrarySet>,
    val includedUnits: List<LibrarySet>,
    val includedUnitIds: Set<String>,
    val studiedUpToIndex: Int?,
    val includeStarterDeck: Boolean,
    val summaryLabel: String,
)

/**
 * Resolves which curriculum units are included in a learner's Daily SRS Session
 * based on how far they've studied so far ("Studied up to Unit X" or custom selection).
 */
object UnitStudyScopeHelper {

    private val numberChunkRegex = Regex("(\\d+|\\D+)")

    /**
     * Sorts library units in natural curriculum order (e.g., "Unit 1", "Unit 2", "Unit 10")
     * with creation timestamp as deterministic tie-breaker.
     */
    fun sortUnitsInCurriculumOrder(sets: List<LibrarySet>): List<LibrarySet> {
        return sets.sortedWith(
            Comparator { a, b ->
                val cmp = compareNatural(a.set.title.trim(), b.set.title.trim())
                if (cmp != 0) cmp else a.set.createdAt.compareTo(b.set.createdAt)
            },
        )
    }

    fun resolve(
        allSets: List<LibrarySet>,
        scope: DailyStudyScope,
    ): ResolvedStudyScope {
        val ordered = sortUnitsInCurriculumOrder(allSets)
        if (ordered.isEmpty()) {
            val label = if (scope.includeStarterDeck) "Starter Deck (20 nouns)" else "No units selected"
            return ResolvedStudyScope(
                orderedUnits = emptyList(),
                includedUnits = emptyList(),
                includedUnitIds = emptySet(),
                studiedUpToIndex = null,
                includeStarterDeck = scope.includeStarterDeck,
                summaryLabel = label,
            )
        }

        val included: List<LibrarySet>
        val upToIdx: Int?

        when (scope.mode) {
            StudyScopeMode.UP_TO_UNIT -> {
                val targetId = scope.studiedUpToSetId
                val foundIdx = if (targetId != null) {
                    ordered.indexOfFirst { it.set.id == targetId }
                } else {
                    -1
                }
                if (foundIdx >= 0) {
                    upToIdx = foundIdx
                    included = ordered.take(foundIdx + 1)
                } else {
                    // Default when no cutoff has been picked yet (or previous cutoff unit was deleted): all units
                    upToIdx = ordered.lastIndex
                    included = ordered
                }
            }
            StudyScopeMode.CUSTOM_UNITS -> {
                upToIdx = null
                included = ordered.filter { it.set.id in scope.selectedSetIds }
            }
        }

        val includedIds = included.map { it.set.id }.toSet()
        val label = buildSummaryLabel(
            ordered = ordered,
            included = included,
            upToIdx = upToIdx,
            scope = scope,
        )

        return ResolvedStudyScope(
            orderedUnits = ordered,
            includedUnits = included,
            includedUnitIds = includedIds,
            studiedUpToIndex = upToIdx,
            includeStarterDeck = scope.includeStarterDeck,
            summaryLabel = label,
        )
    }

    private fun buildSummaryLabel(
        ordered: List<LibrarySet>,
        included: List<LibrarySet>,
        upToIdx: Int?,
        scope: DailyStudyScope,
    ): String {
        val unitPart = when {
            included.isEmpty() -> null
            scope.mode == StudyScopeMode.UP_TO_UNIT && upToIdx != null -> {
                val cutoffTitle = ordered[upToIdx].set.title
                if (included.size == ordered.size && scope.studiedUpToSetId == null) {
                    "All ${ordered.size} ${if (ordered.size == 1) "unit" else "units"}"
                } else {
                    "Up to $cutoffTitle (${included.size}/${ordered.size})"
                }
            }
            included.size == ordered.size -> "All ${ordered.size} units"
            included.size == 1 -> included.first().set.title
            else -> "${included.size} of ${ordered.size} units"
        }

        return when {
            unitPart != null && scope.includeStarterDeck -> "$unitPart + Starter"
            unitPart != null -> unitPart
            scope.includeStarterDeck -> "Starter Deck only"
            else -> "No units selected"
        }
    }

    internal fun compareNatural(a: String, b: String): Int {
        val partsA = numberChunkRegex.findAll(a.lowercase()).map { it.value }.toList()
        val partsB = numberChunkRegex.findAll(b.lowercase()).map { it.value }.toList()
        val count = minOf(partsA.size, partsB.size)
        for (i in 0 until count) {
            val left = partsA[i]
            val right = partsB[i]
            if (left == right) continue
            val leftNum = left.toLongOrNull()
            val rightNum = right.toLongOrNull()
            if (leftNum != null && rightNum != null) {
                val cmp = leftNum.compareTo(rightNum)
                if (cmp != 0) return cmp
            } else {
                val cmp = left.compareTo(right)
                if (cmp != 0) return cmp
            }
        }
        return partsA.size.compareTo(partsB.size)
    }
}
