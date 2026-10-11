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
