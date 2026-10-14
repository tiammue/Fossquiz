package com.fossquiz.app.ui.study

import com.fossquiz.app.data.CardEntity
import java.util.UUID

sealed interface Question {
    val uid: String
    val cardId: String
    val prompt: String
    val answer: String
    val notes: String
    val promptLabel: String
    val attempt: Int

    data class Written(
        override val uid: String = UUID.randomUUID().toString(),
        override val cardId: String,
        override val prompt: String,
        override val answer: String,
        override val notes: String = "",
        override val promptLabel: String,
        override val attempt: Int = 0,
    ) : Question

    data class Choice(
        override val uid: String = UUID.randomUUID().toString(),
        override val cardId: String,
        override val prompt: String,
        override val answer: String,
        override val notes: String = "",
        override val promptLabel: String,
        val options: List<String>,
        override val attempt: Int = 0,
    ) : Question
}

enum class TestDirection {
    A_TO_B,
    B_TO_A,
}

fun buildQuestions(
    cards: List<CardEntity>,
    languageAName: String = "Language A",
    languageBName: String = "Language B",
): List<Question> {
    if (cards.isEmpty()) return emptyList()
    return cards.shuffled().mapIndexed { index, card ->
        val preferWritten = cards.size < 2 || index % 2 == 0
        if (preferWritten) {
            writtenQuestion(cards, card, reverse = index % 4 == 2, languageAName, languageBName)
        } else {
            choiceQuestion(cards, card, reverse = index % 4 == 3, languageAName, languageBName)
                ?: writtenQuestion(cards, card, reverse = false, languageAName, languageBName)
        }
    }
}

fun buildTestQuestions(
    cards: List<CardEntity>,
    languageAName: String = "Language A",
    languageBName: String = "Language B",
    direction: TestDirection = TestDirection.A_TO_B,
): List<Question> {
    if (cards.isEmpty()) return emptyList()
    val isReverse = direction == TestDirection.B_TO_A
    return cards.shuffled().mapIndexed { index, card ->
        val preferWritten = cards.size < 2 || index % 2 == 0
        if (preferWritten) {
            writtenQuestion(cards, card, reverse = isReverse, languageAName, languageBName)
        } else {
            choiceQuestion(cards, card, reverse = isReverse, languageAName, languageBName)
                ?: writtenQuestion(cards, card, reverse = isReverse, languageAName, languageBName)
        }
    }
}

private fun writtenQuestion(
    cards: List<CardEntity>,
    card: CardEntity,
    reverse: Boolean,
    languageAName: String,
    languageBName: String,
): Question.Written {
    val flip = reverse
    return if (flip) {
        Question.Written(
            cardId = card.id,
            prompt = card.languageB,
            answer = card.languageA,
            notes = card.notes,
            promptLabel = "Type the $languageAName",
        )
    } else {
        Question.Written(
            cardId = card.id,
            prompt = card.languageA,
            answer = card.languageB,
            notes = card.notes,
            promptLabel = "Type the $languageBName",
        )
    }
}

private fun choiceQuestion(
    cards: List<CardEntity>,
    card: CardEntity,
    reverse: Boolean,
    languageAName: String,
    languageBName: String,
): Question.Choice? {
    val correct = if (reverse) card.languageA else card.languageB
    val distractors = cards
        .filter { it.id != card.id }
        .map { if (reverse) it.languageA else it.languageB }
        .filter { it != correct }
        .distinct()
        .shuffled()
        .take(3)
    if (distractors.isEmpty()) return null
    return Question.Choice(
        cardId = card.id,
        prompt = if (reverse) card.languageB else card.languageA,
        answer = correct,
        notes = card.notes,
        promptLabel = if (reverse) {
            "Which $languageAName matches?"
        } else {
            "Which $languageBName matches?"
        },
        options = (distractors + correct).distinct().shuffled(),
    )
}
