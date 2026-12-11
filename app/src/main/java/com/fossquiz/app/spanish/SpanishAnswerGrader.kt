package com.fossquiz.app.spanish

import java.text.Normalizer

enum class GradeStatus {
    EXACT,
    CORRECT_WITH_ACCENT_WARNING,
    ARTICLE_LAPSE,
    INCORRECT,
}

data class GradeResult(
    val status: GradeStatus,
    val expectedDisplay: String,
    val accentWarning: String? = null,
    val meaningChangingAccentError: String? = null,
    val articleFeedback: String? = null,
    val genderRuleHint: String? = null,
) {
    val isCorrect: Boolean
        get() = status == GradeStatus.EXACT || status == GradeStatus.CORRECT_WITH_ACCENT_WARNING

    val isPartialArticleLapse: Boolean
        get() = status == GradeStatus.ARTICLE_LAPSE

    val suggestedRating: SrsRating
        get() = when (status) {
            GradeStatus.EXACT -> SrsRating.GOOD
            GradeStatus.CORRECT_WITH_ACCENT_WARNING -> SrsRating.GOOD
            GradeStatus.ARTICLE_LAPSE -> SrsRating.AGAIN
            GradeStatus.INCORRECT -> SrsRating.AGAIN
        }
}

data class ClozeSentenceParts(
    val beforeBlank: String,
    val target: String,
    val afterBlank: String,
)

/**
 * Accent-tolerant, article-enforcing answer grader for Spanish vocabulary learning.
 *
 * Key rules:
 * - Never accepts bare nouns in Stage 1 or cloze blanks expecting an article.
 * - Detects partial article lapses (right noun, wrong or missing article) so the UI
 *   highlights genderRuleHint and re-queues the card in the same session.
 * - Counts missing accents as correct WITH a warning UNLESS the accent difference
 *   changes the Spanish word's meaning (e.g., el vs. él, si vs. sí, ano vs. año).
 */
object SpanishAnswerGrader {

    private val diacriticRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val whitespaceRegex = Regex("\\s+")
    private val edgePunctuation = charArrayOf('.', ',', ';', ':', '!', '?', '\u00A1', '\u00BF', '"', '\'', '\u2018', '\u2019', '\u201C', '\u201D')

    private val meaningChangingPairs: Map<Pair<String, String>, String> = buildMap {
        fun addPair(unaccented: String, accented: String, gloss: String) {
            put(unaccented to accented, gloss)
            put(accented to unaccented, gloss)
        }
        addPair("el", "\u00e9l", "el (the) vs. \u00e9l (he)")
        addPair("tu", "t\u00fa", "tu (your) vs. t\u00fa (you)")
        addPair("mi", "m\u00ed", "mi (my) vs. m\u00ed (me)")
        addPair("si", "s\u00ed", "si (if) vs. s\u00ed (yes)")
        addPair("se", "s\u00e9", "se (reflexive) vs. s\u00e9 (I know)")
        addPair("te", "t\u00e9", "te (you) vs. t\u00e9 (tea)")
        addPair("de", "d\u00e9", "de (of) vs. d\u00e9 (give)")
        addPair("mas", "m\u00e1s", "mas (but) vs. m\u00e1s (more)")
        addPair("esta", "est\u00e1", "esta (this) vs. est\u00e1 (is)")
        addPair("papa", "pap\u00e1", "papa (potato) vs. pap\u00e1 (dad)")
        addPair("ano", "a\u00f1o", "ano vs. a\u00f1o (year)")
        addPair("que", "qu\u00e9", "que (that) vs. qu\u00e9 (what)")
        addPair("como", "c\u00f3mo", "como (like/as) vs. c\u00f3mo (how)")
        addPair("cuando", "cu\u00e1ndo", "cuando (when) vs. cu\u00e1ndo (when?)")
        addPair("donde", "d\u00f3nde", "donde (where) vs. d\u00f3nde (where?)")
        addPair("quien", "qui\u00e9n", "quien (who) vs. qui\u00e9n (who?)")
        addPair("cual", "cu\u00e1l", "cual (which) vs. cu\u00e1l (which?)")
        addPair("cuanto", "cu\u00e1nto", "cuanto (as much) vs. cu\u00e1nto (how much?)")
    }

    /**
     * Splits [sentence] around the first case-insensitive occurrence of [clozeTarget].
     */
    fun buildClozeParts(sentence: String, clozeTarget: String): ClozeSentenceParts {
        val idx = sentence.indexOf(clozeTarget, ignoreCase = true)
        if (idx < 0 || clozeTarget.isBlank()) {
            return ClozeSentenceParts(beforeBlank = "", target = clozeTarget, afterBlank = sentence)
        }
        return ClozeSentenceParts(
            beforeBlank = sentence.substring(0, idx),
            target = sentence.substring(idx, idx + clozeTarget.length),
            afterBlank = sentence.substring(idx + clozeTarget.length),
        )
    }

    /**
     * Stage 1 — Article + Meaning Recognition.
     * Supports either tapping an article chip + typing the noun, OR typing "el problema" directly.
     */
    fun gradeStage1(
        item: VocabItem,
        selectedArticle: SpanishArticle?,
        typedInput: String,
    ): GradeResult {
        val expected = item.displaySpanish
        val cleanedInput = normalizeBasic(typedInput)
        if (cleanedInput.isBlank()) {
            return GradeResult(
                status = GradeStatus.INCORRECT,
                expectedDisplay = expected,
                genderRuleHint = item.genderRuleHint,
            )
        }

        if (item.pos != PartOfSpeech.NOUN || item.article == null) {
            return gradeTextComparison(
                userRaw = typedInput,
                expectedRaw = expected,
                expectedDisplay = expected,
                genderRuleHint = item.genderRuleHint,
            )
        }

        val tokens = cleanedInput.split(' ').filter { it.isNotBlank() }
        val firstToken = tokens.firstOrNull().orEmpty()

        // Explicit check for meaning-changing "él" typed instead of article "el"
        if (firstToken == "\u00e9l" && tokens.size >= 2) {
            return GradeResult(
                status = GradeStatus.INCORRECT,
                expectedDisplay = expected,
                meaningChangingAccentError = "Accent changes meaning: el (the) vs. \u00e9l (he)",
                genderRuleHint = item.genderRuleHint,
            )
        }

        val typedArticle = if (tokens.size >= 2) SpanishArticle.fromText(firstToken) else null
        val effectiveArticle = typedArticle ?: selectedArticle
        val typedNoun = if (typedArticle != null) tokens.drop(1).joinToString(" ") else cleanedInput

        val nounComparison = compareWithAccents(typedNoun, normalizeBasic(item.lemma))

        // Meaning-changing accent mistake inside the noun itself
        if (nounComparison.meaningChangingError != null) {
            return GradeResult(
                status = GradeStatus.INCORRECT,
                expectedDisplay = expected,
                meaningChangingAccentError = nounComparison.meaningChangingError,
                genderRuleHint = item.genderRuleHint,
            )
        }

        if (nounComparison.matched) {
            if (effectiveArticle == null) {
                return GradeResult(
                    status = GradeStatus.ARTICLE_LAPSE,
                    expectedDisplay = expected,
                    articleFeedback = "Include the article! Never practice bare nouns — expected '$expected'.",
                    accentWarning = nounComparison.accentWarning?.let { "Also watch the accent: ${item.lemma}" },
                    genderRuleHint = item.genderRuleHint,
                )
            }
            if (effectiveArticle != item.article) {
                return GradeResult(
                    status = GradeStatus.ARTICLE_LAPSE,
                    expectedDisplay = expected,
                    articleFeedback = "Right noun, wrong article: '${effectiveArticle.text} ${item.lemma}' \u2192 should be '$expected'.",
                    accentWarning = nounComparison.accentWarning?.let { "Also watch the accent: ${item.lemma}" },
                    genderRuleHint = item.genderRuleHint,
                )
            }
            return if (nounComparison.accentWarning != null) {
                GradeResult(
                    status = GradeStatus.CORRECT_WITH_ACCENT_WARNING,
                    expectedDisplay = expected,
                    accentWarning = "Correct! Watch the accent: $expected",
                    genderRuleHint = item.genderRuleHint,
                )
            } else {
                GradeResult(
                    status = GradeStatus.EXACT,
                    expectedDisplay = expected,
                    genderRuleHint = item.genderRuleHint,
                )
            }
        }

        return GradeResult(
            status = GradeStatus.INCORRECT,
            expectedDisplay = expected,
            genderRuleHint = item.genderRuleHint,
        )
    }

    /**
     * Stage 2 — Contextual Cloze Recall.
     * Grades typed input against [VocabItem.exampleSentence.clozeTarget] with accent leniency
     * (except meaning-changing accents) and article-lapse detection.
     */
    fun gradeStage2Cloze(
        item: VocabItem,
        typedInput: String,
    ): GradeResult {
        val target = item.exampleSentence.clozeTarget
        val base = gradeTextComparison(
            userRaw = typedInput,
            expectedRaw = target,
            expectedDisplay = target,
            genderRuleHint = item.genderRuleHint,
        )
        if (base.isCorrect || base.meaningChangingAccentError != null) return base

        // Check for article-only lapse on nouns (e.g., typing "la problema" or bare "problema")
        if (item.pos == PartOfSpeech.NOUN && item.article != null) {
            val articleCheck = detectNounArticleLapse(
                typedInput = typedInput,
                item = item,
                expectedDisplay = target,
            )
            if (articleCheck != null) return articleCheck
        }

        return base
    }

    /**
     * Stage 3 — Production / Free Recall.
     * Grades the full Spanish sentence produced from the German prompt (or the canonical
     * Spanish term when an imported unit card has no example sentence),
     * with accent leniency, meaning-changing accent detection, and article-lapse feedback.
     */
    fun gradeStage3Production(
        item: VocabItem,
        typedInput: String,
    ): GradeResult {
        if (!item.hasExampleSentence) {
            return gradeStage2Cloze(item, typedInput)
        }
        val expectedSentence = item.exampleSentence.spanish
        val base = gradeTextComparison(
            userRaw = typedInput,
            expectedRaw = expectedSentence,
            expectedDisplay = expectedSentence,
            genderRuleHint = item.genderRuleHint,
        )
        if (base.isCorrect || base.meaningChangingAccentError != null) return base

        // Detect if the user produced the sentence correctly except for the target noun's article
        if (item.pos == PartOfSpeech.NOUN && item.article != null) {
            val userTokens = tokenize(typedInput)
            val expectedTokens = tokenize(expectedSentence)
            if (userTokens.size == expectedTokens.size && userTokens.size >= 2) {
                val expectedArticleText = item.article.text
                val expectedLemmaNorm = stripDiacritics(normalizeBasic(item.lemma))
                val mismatchIndices = userTokens.indices.filter { idx ->
                    stripDiacritics(userTokens[idx]) != stripDiacritics(expectedTokens[idx])
                }
                if (mismatchIndices.size == 1) {
                    val idx = mismatchIndices.single()
                    val givenArticle = SpanishArticle.fromText(userTokens[idx])
                    val nextTokenMatchesLemma = idx + 1 < expectedTokens.size &&
                        stripDiacritics(expectedTokens[idx + 1]) == expectedLemmaNorm
                    if (givenArticle != null &&
                        expectedTokens[idx] == expectedArticleText &&
                        nextTokenMatchesLemma &&
                        givenArticle != item.article
                    ) {
                        return GradeResult(
                            status = GradeStatus.ARTICLE_LAPSE,
                            expectedDisplay = expectedSentence,
                            articleFeedback = "Great sentence, wrong article: '${givenArticle.text} ${item.lemma}' \u2192 '${item.displaySpanish}'.",
                            genderRuleHint = item.genderRuleHint,
                        )
                    }
                }
            }
        }

        return base
    }

    private fun detectNounArticleLapse(
        typedInput: String,
        item: VocabItem,
        expectedDisplay: String,
    ): GradeResult? {
        val expectedArticle = item.article ?: return null
        val cleaned = normalizeBasic(typedInput)
        if (cleaned.isBlank()) return null
        val tokens = cleaned.split(' ').filter { it.isNotBlank() }

        // Bare noun entered without article
        if (tokens.size == 1) {
            val cmp = compareWithAccents(tokens[0], normalizeBasic(item.lemma))
            if (cmp.matched && cmp.meaningChangingError == null) {
                return GradeResult(
                    status = GradeStatus.ARTICLE_LAPSE,
                    expectedDisplay = expectedDisplay,
                    articleFeedback = "Missing article! Expected '$expectedDisplay' instead of bare '${item.lemma}'.",
                    accentWarning = cmp.accentWarning?.let { "Also watch the accent: ${item.lemma}" },
                    genderRuleHint = item.genderRuleHint,
                )
            }
            return null
        }

        val firstToken = tokens.first()
        if (firstToken == "\u00e9l") {
            return GradeResult(
                status = GradeStatus.INCORRECT,
                expectedDisplay = expectedDisplay,
                meaningChangingAccentError = "Accent changes meaning: el (the) vs. \u00e9l (he)",
                genderRuleHint = item.genderRuleHint,
            )
        }

        val givenArticle = SpanishArticle.fromText(firstToken) ?: return null
        val rest = tokens.drop(1).joinToString(" ")
        val cmp = compareWithAccents(rest, normalizeBasic(item.lemma))
        if (cmp.matched && cmp.meaningChangingError == null && givenArticle != expectedArticle) {
            return GradeResult(
                status = GradeStatus.ARTICLE_LAPSE,
                expectedDisplay = expectedDisplay,
                articleFeedback = "Right noun, wrong article: '${givenArticle.text} ${item.lemma}' \u2192 '${item.displaySpanish}'.",
                accentWarning = cmp.accentWarning?.let { "Also watch the accent: ${item.lemma}" },
                genderRuleHint = item.genderRuleHint,
            )
        }
        return null
    }

    private fun gradeTextComparison(
        userRaw: String,
        expectedRaw: String,
        expectedDisplay: String,
        genderRuleHint: String?,
    ): GradeResult {
        val userNorm = normalizeBasic(userRaw)
        val expectedNorm = normalizeBasic(expectedRaw)
        if (userNorm.isBlank()) {
            return GradeResult(
                status = GradeStatus.INCORRECT,
                expectedDisplay = expectedDisplay,
                genderRuleHint = genderRuleHint,
            )
        }

        val comparison = compareWithAccents(userNorm, expectedNorm)
        if (comparison.meaningChangingError != null) {
            return GradeResult(
                status = GradeStatus.INCORRECT,
                expectedDisplay = expectedDisplay,
                meaningChangingAccentError = comparison.meaningChangingError,
                genderRuleHint = genderRuleHint,
            )
        }
        if (comparison.matched) {
            return if (comparison.accentWarning != null) {
                GradeResult(
                    status = GradeStatus.CORRECT_WITH_ACCENT_WARNING,
                    expectedDisplay = expectedDisplay,
                    accentWarning = "Correct! Watch the accent: ${comparison.accentWarning}",
                    genderRuleHint = genderRuleHint,
                )
            } else {
                GradeResult(
                    status = GradeStatus.EXACT,
                    expectedDisplay = expectedDisplay,
                    genderRuleHint = genderRuleHint,
                )
            }
        }
        return GradeResult(
            status = GradeStatus.INCORRECT,
            expectedDisplay = expectedDisplay,
            genderRuleHint = genderRuleHint,
        )
    }

    private data class AccentComparison(
        val matched: Boolean,
        val accentWarning: String? = null,
        val meaningChangingError: String? = null,
    )

    private fun compareWithAccents(userNorm: String, expectedNorm: String): AccentComparison {
        if (userNorm == expectedNorm) {
            return AccentComparison(matched = true)
        }

        val userTokens = userNorm.split(' ').filter { it.isNotBlank() }
        val expectedTokens = expectedNorm.split(' ').filter { it.isNotBlank() }
        if (userTokens.size != expectedTokens.size) {
            return AccentComparison(matched = false)
        }

        val accentMismatches = mutableListOf<String>()
        for (i in userTokens.indices) {
            val u = userTokens[i]
            val e = expectedTokens[i]
            if (u == e) continue
            if (stripDiacritics(u) != stripDiacritics(e)) {
                return AccentComparison(matched = false)
            }
            val meaningChange = meaningChangingPairs[u to e]
            if (meaningChange != null) {
                return AccentComparison(
                    matched = false,
                    meaningChangingError = "Accent changes meaning: $meaningChange",
                )
            }
            accentMismatches.add("'$e' (not '$u')")
        }

        return AccentComparison(
            matched = true,
            accentWarning = accentMismatches.joinToString(", ").takeIf { it.isNotEmpty() },
        )
    }

    private fun tokenize(raw: String): List<String> =
        normalizeBasic(raw).split(' ').filter { it.isNotBlank() }

    internal fun normalizeBasic(raw: String): String {
        val collapsed = raw
            .replace('\u00A0', ' ')
            .trim()
            .lowercase()
            .replace(whitespaceRegex, " ")
        return collapsed
            .split(' ')
            .map { token -> token.trim(*edgePunctuation) }
            .filter { it.isNotBlank() }
            .joinToString(" ")
    }

    internal fun stripDiacritics(value: String): String {
        val normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
        return diacriticRegex.replace(normalized, "")
    }
}
