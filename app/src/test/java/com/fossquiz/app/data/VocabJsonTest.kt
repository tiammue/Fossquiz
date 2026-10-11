package com.fossquiz.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VocabJsonTest {
    @Test
    fun parsesCanonicalSet() {
        val raw = """
            {
              "title": "Greetings",
              "description": "Basics",
              "languageAName": "Spanish",
              "languageBName": "English",
              "cards": [
                {"languageA": "hola", "languageB": "hello", "notes": "informal"},
                {"languageA": "adiós", "languageB": "goodbye"}
              ]
            }
        """.trimIndent()
        val set = VocabJson.parse(raw).single()
        assertEquals("Greetings", set.title)
        assertEquals("Spanish", set.languageAName)
        assertEquals("English", set.languageBName)
        assertEquals(2, set.cards.size)
        assertEquals("adiós", set.cards[1].languageA)
        assertEquals("informal", set.cards[0].notes)
    }

    @Test
    fun parsesLegacyTermDefinitionAliases() {
        val raw = """
            [
              {"word": "chat", "meaning": "cat", "note": "animal"},
              {"front": "chien", "back": "dog"},
              {"question": "oiseau", "answer": "bird"}
            ]
        """.trimIndent()
        val set = VocabJson.parse(raw, fallbackTitle = "French").single()
        assertEquals("French", set.title)
        assertEquals("cat", set.cards[0].languageB)
        assertEquals("animal", set.cards[0].notes)
        assertEquals("chien", set.cards[1].languageA)
        assertEquals("bird", set.cards[2].languageB)
    }

    @Test
    fun parsesTripleArrays() {
        val raw = """
            {
              "title": "Pairs",
              "cards": [
                ["hola", "hello", "informal"],
                ["adiós", "goodbye"]
              ]
            }
        """.trimIndent()
        val set = VocabJson.parse(raw).single()
        assertEquals(listOf("hola", "adiós"), set.cards.map { it.languageA })
        assertEquals("informal", set.cards[0].notes)
        assertEquals("", set.cards[1].notes)
    }

    @Test
    fun stripsMarkdownFence() {
        val raw = """
            ```json
            {"title":"Fenced","cards":[{"languageA":"x","languageB":"y","notes":"z"}]}
            ```
        """.trimIndent()
        val set = VocabJson.parse(raw).single()
        assertEquals("Fenced", set.title)
        assertEquals("z", set.cards.single().notes)
    }

    @Test
    fun roundTripsExport() {
        val exported = VocabJson.export(
            title = "Title",
            description = "Desc",
            languageAName = "DE",
            languageBName = "EN",
            cards = listOf(VocabCard("a {b}", "c", "note")),
        )
        val parsed = VocabJson.parse(exported).single()
        assertEquals("Title", parsed.title)
        assertEquals("DE", parsed.languageAName)
        assertEquals("a {b}", parsed.cards.single().languageA)
        assertEquals("note", parsed.cards.single().notes)
    }

    @Test(expected = VocabImportException::class)
    fun rejectsCardMissingLanguageB() {
        VocabJson.parse("""{"cards":[{"languageA":"only"}]}""")
    }

    @Test
    fun promptDocumentsThreeFields() {
        val prompt = VocabJson.LLM_PROMPT
        assertTrue(prompt.contains("languageA"))
        assertTrue(prompt.contains("languageB"))
        assertTrue(prompt.contains("notes"))
        assertTrue(prompt.contains("languageAName"))
        assertTrue(prompt.contains("photo(s) / PDF(s)"))
    }
}
