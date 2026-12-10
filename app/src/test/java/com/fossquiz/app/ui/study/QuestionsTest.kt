package com.fossquiz.app.ui.study

import com.fossquiz.app.data.CardEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionsTest {
    @Test
    fun singleCardAlwaysProducesWrittenQuestion() {
        val cards = listOf(card("1", "hola", "hello", "informal"))
        val questions = buildQuestions(cards, "Spanish", "English")
        assertEquals(1, questions.size)
        assertTrue(questions.single() is Question.Written)
        assertEquals("hola", questions.single().prompt)
        assertEquals("informal", questions.single().notes)
        assertTrue(questions.single().promptLabel.contains("English"))
    }

    @Test
    fun choiceQuestionsIncludeTheCorrectAnswer() {
        val cards = listOf(
            card("1", "a", "1"),
            card("2", "b", "2"),
            card("3", "c", "3"),
            card("4", "d", "4"),
        )
        val questions = buildQuestions(cards)
        assertEquals(4, questions.size)
        questions.filterIsInstance<Question.Choice>().forEach { choice ->
            assertTrue(choice.options.contains(choice.answer))
            assertTrue(choice.options.size in 2..4)
        }
    }

    @Test
    fun testDirectionAToBProducesLanguageAPromptsAndLanguageBAnswers() {
        val cards = listOf(
            card("1", "hola", "hello"),
            card("2", "adios", "goodbye"),
            card("3", "gracias", "thank you"),
            card("4", "por favor", "please"),
        )
        val questions = buildTestQuestions(cards, "Spanish", "English", TestDirection.A_TO_B)
        assertEquals(4, questions.size)
        val cardMap = cards.associateBy { it.id }
        questions.forEach { q ->
            val original = cardMap[q.cardId]!!
            assertEquals(original.languageA, q.prompt)
            assertEquals(original.languageB, q.answer)
            assertTrue(q.promptLabel.contains("English"))
            if (q is Question.Choice) {
                assertTrue(q.options.contains(original.languageB))
                q.options.forEach { opt ->
                    assertTrue(cards.any { it.languageB == opt })
                }
            }
        }
    }

    @Test
    fun testDirectionBToAProducesLanguageBPromptsAndLanguageAAnswers() {
        val cards = listOf(
            card("1", "hola", "hello"),
            card("2", "adios", "goodbye"),
            card("3", "gracias", "thank you"),
            card("4", "por favor", "please"),
        )
        val questions = buildTestQuestions(cards, "Spanish", "English", TestDirection.B_TO_A)
        assertEquals(4, questions.size)
        val cardMap = cards.associateBy { it.id }
        questions.forEach { q ->
            val original = cardMap[q.cardId]!!
            assertEquals(original.languageB, q.prompt)
            assertEquals(original.languageA, q.answer)
            assertTrue(q.promptLabel.contains("Spanish"))
            if (q is Question.Choice) {
                assertTrue(q.options.contains(original.languageA))
                q.options.forEach { opt ->
                    assertTrue(cards.any { it.languageA == opt })
                }
            }
        }
    }

    @Test
    fun singleCardSupportsBToATestDirection() {
        val cards = listOf(card("1", "hola", "hello", "informal"))
        val questions = buildTestQuestions(cards, "Spanish", "English", TestDirection.B_TO_A)
        assertEquals(1, questions.size)
        val q = questions.single()
        assertTrue(q is Question.Written)
        assertEquals("hello", q.prompt)
        assertEquals("hola", q.answer)
        assertEquals("informal", q.notes)
        assertTrue(q.promptLabel.contains("Spanish"))
    }

    @Test
    fun splitMatchRoundsAvoidsSingleCardFinalRound() {
        assertEquals(listOf(listOf(1, 2, 3), listOf(4, 5, 6)), splitMatchRounds((1..6).toList(), 5))
        assertEquals(
            listOf(listOf(1, 2, 3, 4, 5), listOf(6, 7, 8), listOf(9, 10, 11)),
            splitMatchRounds((1..11).toList(), 5),
        )
        assertEquals(listOf(listOf(1, 2, 3, 4, 5)), splitMatchRounds((1..5).toList(), 5))
        assertEquals(listOf(listOf(1, 2)), splitMatchRounds(listOf(1, 2), 5))
        assertEquals(emptyList<List<Int>>(), splitMatchRounds(emptyList<Int>(), 5))
    }

    @Test
    fun multiUnitQuestionsUsePerCardLanguageNames() {
        val c1 = CardEntity(id = "1", setId = "es", languageA = "hola", languageB = "hello", position = 0)
        val c2 = CardEntity(id = "2", setId = "fr", languageA = "bonjour", languageB = "hello", position = 0)
        val langMap = mapOf(
            "es" to ("Spanish" to "English"),
            "fr" to ("French" to "English"),
        )
        val questions = buildTestQuestions(
            cards = listOf(c1, c2),
            direction = TestDirection.B_TO_A,
            cardLanguageNames = langMap,
        )
        val qEs = questions.first { it.cardId == "1" }
        val qFr = questions.first { it.cardId == "2" }
        assertTrue(qEs.promptLabel.contains("Spanish"))
        assertTrue(qFr.promptLabel.contains("French"))
    }

    private fun card(
        id: String,
        languageA: String,
        languageB: String,
        notes: String = "",
    ) = CardEntity(
        id = id,
        setId = "set",
        languageA = languageA,
        languageB = languageB,
        notes = notes,
        position = 0,
    )
}
