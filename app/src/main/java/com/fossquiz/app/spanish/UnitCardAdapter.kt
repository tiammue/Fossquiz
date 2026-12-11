package com.fossquiz.app.spanish

import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.LibrarySet
import java.time.Instant

/**
 * Adapts user-created or imported library units ([LibrarySet] / [CardEntity]) into
 * [VocabItem] entries for the unified FSRS Daily Session, automatically extracting
 * Spanish articles, gender rule hints, and German/English cognates while preserving
 * any persisted [SrsState].
 */
object UnitCardAdapter {

    private val greekMaExceptions = setOf(
        "problema", "sistema", "tema", "programa", "idioma", "clima",
        "poema", "dilema", "diploma", "drama", "fantasma", "panorama",
        "esquema", "sintoma", "s\u00edntoma", "telegrama", "diagrama",
        "mapa", "planeta", "cometa", "poeta", "sof\u00e1", "sofa",
    )

    private val stressedAExceptions = setOf(
        "agua", "alma", "\u00e1guila", "aguila", "hacha", "\u00e1rea", "area", "hambre", "arma", "ala",
    )

    private val irregularFeminineO = setOf("mano", "foto", "moto", "radio")

    fun vocabIdForCard(cardId: String): String = "unit-card-$cardId"

    fun adaptUnits(
        includedUnits: List<LibrarySet>,
        existingStates: Map<String, SrsState>,
        now: Instant = Instant.now(),
    ): List<VocabItem> {
        val defaultDue = now.toString()
        val result = mutableListOf<VocabItem>()

        includedUnits.forEachIndexed { unitIndex, library ->
            val spanishIsB = isSpanishOnSideB(library.set.languageAName, library.set.languageBName)
            library.cards
                .sortedBy { it.position }
                .forEachIndexed { cardIndex, card ->
                    val spanishRaw = (if (spanishIsB) card.languageB else card.languageA).trim()
                    val promptRaw = (if (spanishIsB) card.languageA else card.languageB).trim()
                    if (spanishRaw.isBlank() || promptRaw.isBlank()) return@forEachIndexed

                    val vocabId = vocabIdForCard(card.id)
                    val srs = existingStates[vocabId] ?: SrsState(
                        algorithm = SrsAlgorithm.FSRS,
                        stability = 0.0,
                        difficulty = 5.0,
                        dueDate = defaultDue,
                        reps = 0,
                        lapses = 0,
                    )

                    val parsed = parseSpanishEntry(spanishRaw, promptRaw)
                    val notes = card.notes.trim().takeIf { it.isNotBlank() }

                    result.add(
                        VocabItem(
                            id = vocabId,
                            pos = parsed.pos,
                            article = parsed.article,
                            lemma = parsed.lemma,
                            genderRuleHint = parsed.genderRuleHint,
                            germanTranslation = promptRaw,
                            englishTranslation = null,
                            isCognate = parsed.isCognate,
                            // Preserve curriculum order: earlier units get lower rank so unseen cards flow unit-by-unit
                            frequencyRank = (unitIndex + 1) * 1000 + cardIndex + 1,
                            exampleSentence = ExampleSentence(
                                spanish = "",
                                clozeTarget = parsed.displaySpanish,
                                german = "",
                                wordGlosses = emptyList(),
                            ),
                            srsState = srs,
                            sourceSetId = library.set.id,
                            sourceSetTitle = library.set.title,
                            contextNotes = notes,
                        ),
                    )
                }
        }
        return result
    }

    private data class ParsedSpanish(
        val pos: PartOfSpeech,
        val article: SpanishArticle?,
        val lemma: String,
        val genderRuleHint: String?,
        val isCognate: Boolean,
    ) {
        val displaySpanish: String
            get() = if (article != null) "${article.text} $lemma" else lemma
    }

    private fun parseSpanishEntry(spanishRaw: String, translationRaw: String): ParsedSpanish {
        val tokens = spanishRaw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val leadingArticle = if (tokens.size >= 2) SpanishArticle.fromText(tokens.first()) else null

        if (leadingArticle != null) {
            val lemma = tokens.drop(1).joinToString(" ")
            val hint = inferGenderHint(leadingArticle, lemma)
            val cognate = detectCognate(lemma, translationRaw)
            return ParsedSpanish(
                pos = PartOfSpeech.NOUN,
                article = leadingArticle,
                lemma = lemma,
                genderRuleHint = hint,
                isCognate = cognate,
            )
        }

        val lower = spanishRaw.lowercase()
        val isSingleWord = tokens.size == 1
        val pos = when {
            isSingleWord && (lower.endsWith("ar") || lower.endsWith("er") || lower.endsWith("ir")) ->
                PartOfSpeech.VERB
            else -> PartOfSpeech.PHRASE
        }
        return ParsedSpanish(
            pos = pos,
            article = null,
            lemma = spanishRaw,
            genderRuleHint = null,
            isCognate = detectCognate(spanishRaw, translationRaw),
        )
    }

    private fun inferGenderHint(article: SpanishArticle, lemma: String): String? {
        val lower = lemma.lowercase()
        return when {
            article == SpanishArticle.EL && lower in stressedAExceptions ->
                "Stressed a- exception \u2192 el in singular, feminine adjectives"
            article == SpanishArticle.EL && (lower == "d\u00eda" || lower == "dia") ->
                "Irregular -a ending \u2192 masculine (el), plural los d\u00edas"
            article == SpanishArticle.EL && lower in greekMaExceptions ->
                "Greek -ma/-pa/-ta root \u2192 masculine (el)"
            article == SpanishArticle.LA && lower in irregularFeminineO ->
                "Irregular -o ending \u2192 feminine (la)"
            (article == SpanishArticle.LA || article == SpanishArticle.LAS) &&
                (lower.endsWith("ci\u00f3n") || lower.endsWith("cion") || lower.endsWith("si\u00f3n") || lower.endsWith("sion")) ->
                "Ending -ci\u00f3n/-si\u00f3n (DE -tion) \u2192 always feminine (la)"
            (article == SpanishArticle.LA || article == SpanishArticle.LAS) &&
                (lower.endsWith("dad") || lower.endsWith("tad")) ->
                "Ending -dad/-tad (DE -t\u00e4t) \u2192 always feminine (la)"
            article.gender == GrammaticalGender.MASCULINE && (lower.endsWith("o") || lower.endsWith("os")) ->
                "Standard -o ending \u2192 masculine (${article.text})"
            article.gender == GrammaticalGender.FEMININE && (lower.endsWith("a") || lower.endsWith("as")) ->
                "Standard -a ending \u2192 feminine (${article.text})"
            else -> null
        }
    }

    private fun detectCognate(spanishLemma: String, translationRaw: String): Boolean {
        val es = SpanishAnswerGrader.stripDiacritics(spanishLemma.lowercase()).trim()
        if (es.length < 4 || es.contains(' ')) return false
        val tr = SpanishAnswerGrader.stripDiacritics(translationRaw.lowercase())
            .removePrefix("der ")
            .removePrefix("die ")
            .removePrefix("das ")
            .removePrefix("the ")
            .substringBefore('/')
            .substringBefore(',')
            .trim()
        if (tr.length < 4) return false

        if (es.endsWith("cion") && tr.endsWith("tion")) return true
        if (es.endsWith("dad") && tr.endsWith("tat")) return true
        if (es.endsWith("ma") && tr.length >= 4 && es.take(4) == tr.take(4)) return true
        val prefixLen = minOf(5, es.length, tr.length)
        return prefixLen >= 5 && es.take(prefixLen) == tr.take(prefixLen)
    }

    private fun isSpanishOnSideB(langAName: String, langBName: String): Boolean {
        val a = langAName.lowercase()
        val b = langBName.lowercase()
        val aIsSpanish = "span" in a || "espa" in a || a.trim() == "es"
        val bIsSpanish = "span" in b || "espa" in b || b.trim() == "es"
        if (bIsSpanish && !aIsSpanish) return true
        if (aIsSpanish && !bIsSpanish) return false

        val aIsGermanOrEng = "german" in a || "deutsch" in a || "engl" in a || a.trim() == "de" || a.trim() == "en"
        val bIsGermanOrEng = "german" in b || "deutsch" in b || "engl" in b || b.trim() == "de" || b.trim() == "en"
        return aIsGermanOrEng && !bIsGermanOrEng
    }
}
