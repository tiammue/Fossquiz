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
