package com.fossquiz.app.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@OptIn(ExperimentalSerializationApi::class)
object VocabJson {
    val LLM_PROMPT: String = """
Extract the vocabularies from this photo(s) / PDF(s) and give them to me in this format.

Return only JSON. No markdown fences, no commentary. Prefer this exact shape:

{
  "title": "Short title for this vocabulary set",
  "description": "Optional one-line description of the source or topic",
  "languageAName": "e.g. Spanish",
  "languageBName": "e.g. English",
  "cards": [
    {
      "languageA": "word or phrase in language A",
      "languageB": "translation or phrase in language B",
      "notes": "optional hint, example sentence, gender, or other detail"
    }
  ]
}

Accepted field names (any of these work):
- Set title: title, name, topic
- Set description: description, desc, summary
- Language labels: languageAName / languageBName (or sideAName / sideBName)
- Card list: cards, vocabularies, vocabulary, terms, words, items, entries
- Language A: languageA, a, sideA, term, front, word, question, prompt, source, vocabulary, vocab, phrase
- Language B: languageB, b, sideB, definition, back, meaning, answer, translation, target, def
- Notes: notes, note, comment, hint, remark, example
- Several sets in one file: wrap them in "sets", "studySets", or "decks"
- A bare JSON array of card objects is also fine
- Arrays like [languageA, languageB] or [languageA, languageB, notes] are also fine

Rules:
- Read every attached photo and PDF. Combine all vocabulary items into one JSON object unless the sources are clearly separate topics; in that case return {"sets":[...]} with one set per topic.
- One card per vocabulary item. Do not merge unrelated entries.
- Keep original spelling, accents, articles, and capitalization.
- If an item has several meanings, join them in languageB separated by "; ".
- Put gender, register, example sentences, and other extras in "notes" (empty string if none).
- Skip page numbers, running headers, and instructions that are not vocabulary.
- Do not invent vocabularies that are not in the source.
- Prefer languageA / languageB / notes / cards when you can; the aliases above are only for flexibility.
""".trimIndent()

    private val parser = Json {
        isLenient = true
        ignoreUnknownKeys = true
        allowTrailingComma = true
    }

    private val printer = Json { prettyPrint = true }

    private val titleKeys = listOf("title", "name", "topic", "set")
    private val descriptionKeys = listOf("description", "desc", "summary")
    private val languageANameKeys = listOf("languageAName", "sideAName", "languageALabel", "langA", "from")
    private val languageBNameKeys = listOf("languageBName", "sideBName", "languageBLabel", "langB", "to")
    private val cardListKeys = listOf(
        "cards",
        "vocabularies",
        "vocabulary",
        "terms",
        "words",
        "items",
        "entries",
    )
    private val setListKeys = listOf("sets", "studySets", "decks")
    private val languageAKeys = listOf(
        "languageA",
        "language_a",
        "a",
        "sideA",
        "term",
        "front",
        "word",
        "question",
        "prompt",
        "source",
        "vocabulary",
        "vocab",
        "phrase",
    )
    private val languageBKeys = listOf(
        "languageB",
        "language_b",
        "b",
        "sideB",
        "definition",
        "back",
        "meaning",
        "answer",
        "translation",
        "target",
        "def",
    )
    private val notesKeys = listOf("notes", "note", "comment", "hint", "remark", "example")

    fun parse(raw: String, fallbackTitle: String = "Imported vocabulary"): List<ImportedSet> {
        val element = try {
            parser.parseToJsonElement(extractJson(raw))
        } catch (_: SerializationException) {
            throw VocabImportException("That text isn't valid JSON.")
        } catch (_: IllegalArgumentException) {
            throw VocabImportException("That text isn't valid JSON.")
        }
        val sets = when (element) {
            is JsonArray -> parseTopLevelArray(element, fallbackTitle)
            is JsonObject -> parseTopLevelObject(element, fallbackTitle)
            else -> throw VocabImportException("JSON must be an object or an array.")
        }
        if (sets.isEmpty()) throw VocabImportException("No vocabulary found in that file.")
        return sets
    }

    fun export(
        title: String,
        description: String,
        cards: List<VocabCard>,
        languageAName: String = "Language A",
        languageBName: String = "Language B",
    ): String {
        val obj = buildJsonObject {
            put("title", title)
            put("description", description)
            put("languageAName", languageAName)
            put("languageBName", languageBName)
            put(
                "cards",
                buildJsonArray {
                    cards.forEach { card ->
                        add(
                            buildJsonObject {
                                put("languageA", card.languageA)
                                put("languageB", card.languageB)
                                put("notes", card.notes)
                            },
                        )
                    }
                },
            )
        }
        return printer.encodeToString(JsonElement.serializer(), obj)
    }

    fun fallbackTitleFromFileName(name: String?): String {
        if (name.isNullOrBlank()) return "Imported vocabulary"
        val stripped = name.substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        return stripped.ifBlank { "Imported vocabulary" }
    }

    private fun parseTopLevelObject(obj: JsonObject, fallbackTitle: String): List<ImportedSet> {
        val setArray = obj.array(setListKeys)
        if (setArray != null && setArray.any { it is JsonObject && it.looksLikeSet() }) {
            return setArray.mapIndexedNotNull { index, element ->
                val child = element as? JsonObject ?: return@mapIndexedNotNull null
                parseOneSet(child, "$fallbackTitle ${index + 1}")
            }
        }
        return listOf(parseOneSet(obj, fallbackTitle))
    }

    private fun parseTopLevelArray(array: JsonArray, fallbackTitle: String): List<ImportedSet> {
        if (array.isEmpty()) throw VocabImportException("The JSON array is empty.")
        val objects = array.filterIsInstance<JsonObject>()
        val pairCards = array.mapIndexedNotNull { index, element ->
            when (element) {
                is JsonArray -> parsePairArray(element, index)
                else -> null
            }
        }
        if (objects.isEmpty() && pairCards.isNotEmpty()) {
            return listOf(ImportedSet(fallbackTitle, "", cards = pairCards))
        }
        if (objects.isEmpty()) throw VocabImportException("The JSON array has no vocabulary objects.")
        val setLike = objects.count { it.looksLikeSet() }
        val cardLike = objects.count { it.looksLikeCard() }
        return if (setLike > 0 && setLike >= cardLike) {
            objects.mapIndexedNotNull { index, obj ->
                if (!obj.looksLikeSet() && obj.looksLikeCard()) return@mapIndexedNotNull null
                parseOneSet(obj, "$fallbackTitle ${index + 1}")
            }
        } else {
            listOf(
                ImportedSet(
                    title = fallbackTitle,
                    description = "",
                    cards = parseCards(array),
                ),
            )
        }
    }

    private fun parseOneSet(obj: JsonObject, fallbackTitle: String): ImportedSet {
        if (obj.looksLikeCard() && !obj.looksLikeSet()) {
            return ImportedSet(
                title = fallbackTitle,
                description = "",
                cards = parseCards(JsonArray(listOf(obj))),
            )
        }
        val cardArray = obj.array(cardListKeys)
            ?: throw VocabImportException("Couldn't find a list of cards. Expected a \"cards\" array.")
        val cards = parseCards(cardArray)
        if (cards.isEmpty()) throw VocabImportException("The card list is empty.")
        return ImportedSet(
            title = obj.text(titleKeys) ?: fallbackTitle,
            description = obj.text(descriptionKeys).orEmpty(),
            languageAName = obj.text(languageANameKeys) ?: "Language A",
            languageBName = obj.text(languageBNameKeys) ?: "Language B",
            cards = cards,
        )
    }

    private fun parseCards(array: JsonArray): List<VocabCard> {
        if (array.isEmpty()) return emptyList()
        return array.mapIndexed { index, element ->
            when (element) {
                is JsonObject -> {
                    val languageA = element.text(languageAKeys).orEmpty()
                    val languageB = element.text(languageBKeys).orEmpty()
                    val notes = element.text(notesKeys).orEmpty()
                    if (languageA.isEmpty() || languageB.isEmpty()) {
                        val hint = languageA.ifEmpty { languageB }.take(40).ifBlank { "card ${index + 1}" }
                        throw VocabImportException("Every card needs language A and language B. Check \"$hint\".")
                    }
                    VocabCard(languageA, languageB, notes)
                }
                is JsonArray -> parsePairArray(element, index)
                    ?: throw VocabImportException("Card ${index + 1} must be an object or a [A, B] / [A, B, notes] array.")
                else -> throw VocabImportException("Card ${index + 1} is not an object.")
            }
        }
    }

    private fun parsePairArray(array: JsonArray, index: Int): VocabCard? {
        if (array.size < 2) return null
        val languageA = array[0].asTrimmedText() ?: return null
        val languageB = array[1].asTrimmedText() ?: return null
        val notes = if (array.size >= 3) array[2].asTrimmedText().orEmpty() else ""
        if (languageA.isEmpty() || languageB.isEmpty()) {
            throw VocabImportException("Every card needs language A and language B. Check pair ${index + 1}.")
        }
        return VocabCard(languageA, languageB, notes)
    }

    private fun extractJson(raw: String): String {
        var source = raw.trim().removePrefix("\uFEFF")
        if (source.isEmpty()) throw VocabImportException("The file is empty.")
        val fence = Regex("^```(?:json|JSON)?\\s*\\R([\\s\\S]*?)\\R?```\\s*$")
        val fenced = fence.find(source)
        if (fenced != null) {
            source = fenced.groupValues[1].trim()
        }
        val start = source.indexOfFirst { it == '{' || it == '[' }
        if (start < 0) throw VocabImportException("No JSON object or array found.")
        var depth = 0
        var inString = false
        var escape = false
        for (index in start until source.length) {
            val char = source[index]
            if (inString) {
                if (escape) {
                    escape = false
                } else if (char == '\\') {
                    escape = true
                } else if (char == '"') {
                    inString = false
                }
                continue
            }
            when (char) {
                '"' -> inString = true
                '{', '[' -> depth++
                '}', ']' -> {
                    depth--
                    if (depth == 0) return source.substring(start, index + 1)
                }
            }
        }
        throw VocabImportException("JSON looks incomplete.")
    }

    private fun JsonObject.looksLikeSet(): Boolean = array(cardListKeys) != null || array(setListKeys) != null

    private fun JsonObject.looksLikeCard(): Boolean =
        text(languageAKeys) != null || text(languageBKeys) != null

    private fun JsonObject.text(keys: List<String>): String? {
        for (wanted in keys) {
            val value = entries.firstOrNull { it.key.equals(wanted, ignoreCase = true) }?.value ?: continue
            val content = value.asTrimmedText() ?: continue
            if (content.isNotEmpty()) return content
        }
        return null
    }

    private fun JsonObject.array(keys: List<String>): JsonArray? {
        for (wanted in keys) {
            val value = entries.firstOrNull { it.key.equals(wanted, ignoreCase = true) }?.value ?: continue
            if (value is JsonArray) return value
        }
        return null
    }

    private fun JsonElement.asTrimmedText(): String? {
        if (this is JsonNull) return null
        val primitive = this as? JsonPrimitive ?: return null
        val content = primitive.content.trim()
        return content.takeUnless { it.isEmpty() || it == "null" }
    }
}
