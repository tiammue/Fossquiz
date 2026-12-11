package com.fossquiz.app.spanish

import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.DailyStudyScope
import com.fossquiz.app.data.LibrarySet
import com.fossquiz.app.data.StudyScopeMode
import com.fossquiz.app.data.StudySetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class UnitStudyScopeHelperTest {
    private val now = Instant.parse("2026-12-11T14:00:00Z")

    private fun makeUnit(
        id: String,
        title: String,
        langA: String = "Spanish",
        langB: String = "German",
        cards: List<Pair<String, String>> = listOf("el libro" to "das Buch"),
        createdAt: Long = 1000L,
    ): LibrarySet {
        val set = StudySetEntity(
            id = id,
            title = title,
            description = "",
            languageAName = langA,
            languageBName = langB,
            createdAt = createdAt,
            updatedAt = createdAt,
        )
        val entities = cards.mapIndexed { idx, (a, b) ->
            CardEntity(
                id = "$id-c$idx",
                setId = id,
                languageA = a,
                languageB = b,
                notes = "",
                position = idx,
            )
        }
        return LibrarySet(set, entities)
    }

    @Test
    fun sortUnitsUsesNaturalNumberOrdering() {
        val units = listOf(
            makeUnit("u10", "Unit 10"),
            makeUnit("u2", "Unit 2"),
            makeUnit("u1", "Unit 1"),
            makeUnit("u3", "Unit 3"),
        )
        val sorted = UnitStudyScopeHelper.sortUnitsInCurriculumOrder(units)
        assertEquals(listOf("Unit 1", "Unit 2", "Unit 3", "Unit 10"), sorted.map { it.set.title })
    }

    @Test
    fun upToUnitModeIncludesUnitsThroughCutoffAndExcludesLaterUnits() {
        val units = listOf(
            makeUnit("u10", "Unit 10"),
            makeUnit("u2", "Unit 2"),
            makeUnit("u1", "Unit 1"),
            makeUnit("u3", "Unit 3"),
        )
        val scope = DailyStudyScope(
            mode = StudyScopeMode.UP_TO_UNIT,
            studiedUpToSetId = "u2",
            includeStarterDeck = false,
        )
        val resolved = UnitStudyScopeHelper.resolve(units, scope)
        assertEquals(listOf("u1", "u2"), resolved.includedUnits.map { it.set.id })
        assertEquals(setOf("u1", "u2"), resolved.includedUnitIds)
        assertEquals(1, resolved.studiedUpToIndex)
        assertEquals("Up to Unit 2 (2/4)", resolved.summaryLabel)
    }

    @Test
    fun customUnitsModeIncludesOnlySelectedIds() {
        val units = listOf(
            makeUnit("u1", "Unit 1"),
            makeUnit("u2", "Unit 2"),
            makeUnit("u3", "Unit 3"),
        )
        val scope = DailyStudyScope(
            mode = StudyScopeMode.CUSTOM_UNITS,
            selectedSetIds = setOf("u1", "u3"),
            includeStarterDeck = true,
        )
        val resolved = UnitStudyScopeHelper.resolve(units, scope)
        assertEquals(listOf("u1", "u3"), resolved.includedUnits.map { it.set.id })
        assertNull(resolved.studiedUpToIndex)
        assertTrue(resolved.summaryLabel.contains("2 of 3 units"))
        assertTrue(resolved.summaryLabel.contains("Starter"))
    }

    @Test
    fun unitCardAdapterExtractsArticlesGenderHintsCognatesAndPreservesSrsState() {
        val unit1 = makeUnit(
            id = "u1",
            title = "Unit 1",
            langA = "German",
            langB = "Spanish",
            cards = listOf(
                "das Problem" to "el problema",
                "die Information" to "la informaci\u00f3n",
                "sprechen" to "hablar",
            ),
        )
        val existingId = UnitCardAdapter.vocabIdForCard("u1-c0")
        val existingSrs = SrsState(
            algorithm = SrsAlgorithm.FSRS,
            stability = 9.5,
            difficulty = 4.2,
            dueDate = now.plusSeconds(86_400L).toString(),
            reps = 3,
            lapses = 0,
        )

        val adapted = UnitCardAdapter.adaptUnits(
            includedUnits = listOf(unit1),
            existingStates = mapOf(existingId to existingSrs),
            now = now,
        )

        assertEquals(3, adapted.size)

        val problem = adapted[0]
        assertEquals(PartOfSpeech.NOUN, problem.pos)
        assertEquals(SpanishArticle.EL, problem.article)
        assertEquals("problema", problem.lemma)
        assertEquals("das Problem", problem.germanTranslation)
        assertEquals("el problema", problem.displaySpanish)
        assertTrue(problem.isCognate)
        assertTrue(problem.isIrregularGender)
        assertNotNull(problem.genderRuleHint)
        assertEquals(existingSrs, problem.srsState)
        assertEquals("u1", problem.sourceSetId)
        assertEquals("Unit 1", problem.sourceSetTitle)
        assertFalse(problem.hasExampleSentence)

        val info = adapted[1]
        assertEquals(PartOfSpeech.NOUN, info.pos)
        assertEquals(SpanishArticle.LA, info.article)
        assertTrue(info.isCognate)

        val verb = adapted[2]
        assertEquals(PartOfSpeech.VERB, verb.pos)
        assertNull(verb.article)
        assertEquals("hablar", verb.displaySpanish)

        // Stage 3 grading on unit cards without example sentence grades canonical Spanish term
        val grade = SpanishAnswerGrader.gradeStage3Production(problem, "el problema")
        assertEquals(GradeStatus.EXACT, grade.status)
    }
}
