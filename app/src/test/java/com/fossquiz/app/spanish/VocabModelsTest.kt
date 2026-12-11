package com.fossquiz.app.spanish

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class VocabModelsTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test(expected = IllegalArgumentException::class)
    fun nounWithoutArticleIsRejected() {
        VocabItem(
            id = "test-1",
            pos = PartOfSpeech.NOUN,
            article = null,
            lemma = "mesa",
            germanTranslation = "der Tisch",
            frequencyRank = 100,
            exampleSentence = ExampleSentence("La mesa es grande.", "La mesa", "Der Tisch ist groß."),
            srsState = SrsState(dueDate = Instant.EPOCH.toString()),
        )
    }

    @Test
    fun displaySpanishAlwaysBundlesArticleWithNoun() {
        val items = SpanishSeedData.defaultItems(Instant.EPOCH)
        items.forEach { item ->
            assertNotNull(item.article)
            assertEquals("${item.article!!.text} ${item.lemma}", item.displaySpanish)
            assertTrue(item.displaySpanish.startsWith("${item.article!!.text} "))
        }
    }

    @Test
    fun seedDatasetCoversAllRequiredCategoriesAndWordGlosses() {
        val items = SpanishSeedData.defaultItems(Instant.EPOCH)
        assertTrue("Expected 15-20 seed items, got ${items.size}", items.size in 15..20)
        assertEquals(items.size, items.map { it.id }.distinct().size)

        val byDisplay = items.associateBy { it.displaySpanish }
        // Standard -o / -a
        assertTrue("el libro" in byDisplay)
        assertTrue("la mesa" in byDisplay)
        // German cognates (-ción, -dad)
        assertTrue(items.any { it.isCognate && it.lemma.endsWith("ci\u00f3n") })
        assertTrue(items.any { it.isCognate && it.lemma.endsWith("dad") })
        // Greek -ma/-pa/-ta masculine words
        assertTrue("el problema" in byDisplay)
        assertTrue("el mapa" in byDisplay)
        assertTrue("el planeta" in byDisplay)
        // Stressed a- exception
        assertTrue("el agua" in byDisplay)

        items.forEach { item ->
            assertFalse("Missing genderRuleHint for ${item.displaySpanish}", item.genderRuleHint.isNullOrBlank())
            assertTrue(
                "German translation should include German article for ${item.displaySpanish}: ${item.germanTranslation}",
                item.germanTranslation.startsWith("der ") ||
                    item.germanTranslation.startsWith("die ") ||
                    item.germanTranslation.startsWith("das "),
            )
            assertTrue(
                "clozeTarget '${item.exampleSentence.clozeTarget}' must exist inside '${item.exampleSentence.spanish}'",
                item.exampleSentence.spanish.contains(item.exampleSentence.clozeTarget, ignoreCase = true),
            )
            assertTrue(
                "Example sentence should include word-by-word glosses for ${item.displaySpanish}",
                item.exampleSentence.wordGlosses.size >= 3,
            )
            assertTrue(
                "Word glosses should mark the cloze target for ${item.displaySpanish}",
                item.exampleSentence.wordGlosses.any { it.isClozeTarget },
            )
        }
    }

    @Test
    fun irregularGenderFlagIdentifiesRuleBreakersAccurately() {
        val byDisplay = SpanishSeedData.defaultItems(Instant.EPOCH).associateBy { it.displaySpanish }
        assertTrue(byDisplay.getValue("el problema").isIrregularGender)
        assertTrue(byDisplay.getValue("el mapa").isIrregularGender)
        assertTrue(byDisplay.getValue("el planeta").isIrregularGender)
        assertTrue(byDisplay.getValue("el agua").isIrregularGender)
        assertTrue(byDisplay.getValue("la mano").isIrregularGender)
        assertTrue(byDisplay.getValue("el d\u00eda").isIrregularGender)

        assertFalse(byDisplay.getValue("el libro").isIrregularGender)
        assertFalse(byDisplay.getValue("la mesa").isIrregularGender)
        assertFalse(byDisplay.getValue("la informaci\u00f3n").isIrregularGender)
    }

    @Test
    fun jsonAndRoomEntityRoundTripsPreserveAllFields() {
        val original = SpanishSeedData.defaultItems(Instant.parse("2026-12-11T08:00:00Z"))
            .first { it.displaySpanish == "el problema" }

        val encoded = json.encodeToString(original)
        assertTrue(encoded.contains("\"pos\":\"noun\""))
        assertTrue(encoded.contains("\"article\":\"el\""))
        assertTrue(encoded.contains("\"algorithm\":\"fsrs\""))

        val decoded = json.decodeFromString<VocabItem>(encoded)
        assertEquals(original, decoded)

        val entity = SpanishVocabEntity.fromVocabItem(original)
        assertEquals(original, entity.toVocabItem())
    }
}
