package com.fossquiz.app.basics

import com.fossquiz.app.ui.study.buildQuestions
import com.fossquiz.app.ui.study.buildTestQuestions
import com.fossquiz.app.ui.study.splitMatchRounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BasicsRepositoryTest {

    @Test
    fun germanToSpanishIncludesCoreBasicsAndGrammarTopics() {
        val basics = BasicsRepository.basicsTopics(BasicsLanguage.GERMAN, BasicsLanguage.SPANISH)
        val grammar = BasicsRepository.grammarTopics(BasicsLanguage.GERMAN, BasicsLanguage.SPANISH)

        val basicIds = basics.map { it.id }
        assertTrue("colors" in basicIds)
        assertTrue("numbers" in basicIds)
        assertTrue("pronouns" in basicIds)

        val grammarIds = grammar.map { it.id }
        assertTrue("grammar_tempus" in grammarIds)
        assertTrue("grammar_endings" in grammarIds)
        assertTrue("grammar_articles" in grammarIds)
        assertTrue("grammar_prepositions" in grammarIds)
        assertTrue("grammar_core" in grammarIds)

        val tempus = grammar.first { it.id == "grammar_tempus" }
        assertTrue("Tempus should include conjugation guide tables", tempus.rules.isNotEmpty())
        assertTrue("Tempus should have sub-groups", tempus.subGroups.size >= 4)
        assertTrue("Tempus should localize prompts for German", tempus.cards.any { it.languageA.contains("ich spreche") })
    }

    @Test
    fun allLanguagePairsProduceValidNonBlankUniqueCards() {
        for (from in BasicsLanguage.entries) {
            for (to in BasicsLanguage.entries) {
                if (from == to) continue
                val topics = BasicsRepository.topicsFor(from, to)
                assertTrue("Expected both basics and grammar for $from -> $to", topics.size >= 8)

                for (topic in topics) {
                    assertTrue(
                        "Topic ${topic.id} ($from -> $to) must have at least 2 cards for Match mode",
                        topic.cards.size >= 2,
                    )
                    val ids = topic.cards.map { it.id }
                    assertEquals(
                        "Card IDs must be unique in ${topic.id} ($from -> $to)",
                        ids.size,
                        ids.distinct().size,
                    )
                    for (card in topic.cards) {
                        assertTrue("Blank languageA in ${topic.id}/${card.id}", card.languageA.isNotBlank())
                        assertTrue("Blank languageB in ${topic.id}/${card.id}", card.languageB.isNotBlank())
                    }
                    for (sub in topic.subGroups) {
                        val subCards = topic.cardsForSubGroup(sub.id)
                        assertTrue(
                            "SubGroup ${sub.id} in ${topic.id} ($from -> $to) should have cards",
                            subCards.isNotEmpty(),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun subGroupFilteringAndStudyModesWorkCleanly() {
        val cards = BasicsRepository.cardsFor(
            topicId = "grammar_tempus",
            from = BasicsLanguage.GERMAN,
            to = BasicsLanguage.SPANISH,
            subGroupId = "indefinido",
        )
        assertEquals(6, cards.size)
        assertTrue(cards.any { it.languageB == "hablé" })

        val learnQuestions = buildQuestions(cards, "German", "Spanish")
        assertEquals(cards.size, learnQuestions.size)

        val testQuestions = buildTestQuestions(cards, "German", "Spanish")
        assertEquals(cards.size, testQuestions.size)

        val matchRounds = splitMatchRounds(cards)
        assertTrue(matchRounds.isNotEmpty())
        assertTrue(matchRounds.all { it.size >= 2 })
    }

    @Test
    fun toImportedSetPreservesLanguageNamesAndCards() {
        val topic = BasicsRepository.topicById("colors", BasicsLanguage.ENGLISH, BasicsLanguage.FRENCH)
        assertNotNull(topic)
        val imported = BasicsRepository.toImportedSet(topic!!, BasicsLanguage.ENGLISH, BasicsLanguage.FRENCH)

        assertEquals("English", imported.languageAName)
        assertEquals("French", imported.languageBName)
        assertTrue(imported.title.contains("Colors"))
        assertTrue(imported.title.contains("EN → FR"))
        assertEquals(topic.cards.size, imported.cards.size)
        assertTrue(imported.cards.any { it.languageA == "red" && it.languageB == "rouge" })
    }

    @Test
    fun sameLanguageFallbackNeverReturnsEmptyTopics() {
        val topics = BasicsRepository.topicsFor(BasicsLanguage.SPANISH, BasicsLanguage.SPANISH)
        assertTrue(topics.isNotEmpty())
        assertTrue(topics.all { it.cards.isNotEmpty() })
    }
}
