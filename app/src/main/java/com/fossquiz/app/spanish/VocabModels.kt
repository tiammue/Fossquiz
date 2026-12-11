package com.fossquiz.app.spanish

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class PartOfSpeech(val wireValue: String) {
    @SerialName("noun")
    NOUN("noun"),

    @SerialName("verb")
    VERB("verb"),

    @SerialName("adjective")
    ADJECTIVE("adjective"),

    @SerialName("phrase")
    PHRASE("phrase"),
}

enum class GrammaticalGender {
    MASCULINE,
    FEMININE,
}

@Serializable
enum class SpanishArticle(
    val text: String,
    val gender: GrammaticalGender,
    val isPlural: Boolean,
) {
    @SerialName("el")
    EL("el", GrammaticalGender.MASCULINE, isPlural = false),

    @SerialName("la")
    LA("la", GrammaticalGender.FEMININE, isPlural = false),

    @SerialName("los")
    LOS("los", GrammaticalGender.MASCULINE, isPlural = true),

    @SerialName("las")
    LAS("las", GrammaticalGender.FEMININE, isPlural = true),
    ;

    companion object {
        fun fromText(raw: String?): SpanishArticle? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.text.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

@Serializable
enum class SrsAlgorithm(val wireValue: String) {
    @SerialName("fsrs")
    FSRS("fsrs"),

    @SerialName("sm2")
    SM2("sm2"),
}

enum class SrsRating(val value: Int, val label: String, val shortcut: String) {
    AGAIN(1, "Again", "1"),
    HARD(2, "Hard", "2"),
    GOOD(3, "Good", "3"),
    EASY(4, "Easy", "4"),
    ;

    companion object {
        fun fromKeyDigit(digit: Int): SrsRating? = entries.firstOrNull { it.value == digit }
    }
}

enum class ReviewStage(
    val number: Int,
    val shortLabel: String,
    val title: String,
    val description: String,
) {
    STAGE_1_ARTICLE_RECOGNITION(
        number = 1,
        shortLabel = "Stage 1",
        title = "Article + Meaning",
        description = "Recall the article and Spanish noun together",
    ),
    STAGE_2_CONTEXTUAL_CLOZE(
        number = 2,
        shortLabel = "Stage 2",
        title = "Contextual Cloze",
        description = "Complete the Spanish sentence from context",
    ),
    STAGE_3_FREE_PRODUCTION(
        number = 3,
        shortLabel = "Stage 3",
        title = "Free Production",
        description = "Produce the Spanish phrase or sentence from German",
    ),
}

@Serializable
data class SentenceWordGloss(
    val germanWord: String,
    val spanishWord: String,
    val grammarNote: String? = null,
    val isClozeTarget: Boolean = false,
)

@Serializable
data class ExampleSentence(
    val spanish: String,
    val clozeTarget: String,
    val german: String,
    val wordGlosses: List<SentenceWordGloss> = emptyList(),
)

@Serializable
data class SrsState(
    val algorithm: SrsAlgorithm = SrsAlgorithm.FSRS,
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val dueDate: String,
    val reps: Int = 0,
    val lapses: Int = 0,
)

@Serializable
data class VocabItem(
    val id: String,
    val pos: PartOfSpeech,
    val article: SpanishArticle? = null,
    val lemma: String,
    val genderRuleHint: String? = null,
    val germanTranslation: String,
    val englishTranslation: String? = null,
    val isCognate: Boolean = false,
    val frequencyRank: Int,
    val exampleSentence: ExampleSentence,
    val srsState: SrsState,
    val sourceSetId: String? = null,
    val sourceSetTitle: String? = null,
    val contextNotes: String? = null,
) {
    init {
        require(lemma.isNotBlank()) { "VocabItem lemma must not be blank (id=$id)" }
        if (pos == PartOfSpeech.NOUN) {
            require(article != null) { "Noun VocabItem must specify an article (id=$id, lemma=$lemma)" }
        }
    }

    /**
     * Canonical display form. For nouns, always bundles article and lemma as one unit
     * so bare nouns are never rendered outside cloze blanks.
     */
    val displaySpanish: String
        get() = if (article != null) "${article.text} $lemma" else lemma

    /**
     * True when this item has a distinct full example sentence suitable for Stage 2 cloze
     * and Stage 3 sentence production (as opposed to a standalone vocab card imported from a unit).
     */
    val hasExampleSentence: Boolean
        get() = exampleSentence.spanish.isNotBlank() &&
            exampleSentence.german.isNotBlank() &&
            !exampleSentence.spanish.trim().equals(displaySpanish.trim(), ignoreCase = true)

    val unitLabel: String
        get() = sourceSetTitle?.takeIf { it.isNotBlank() } ?: "Starter Deck"

    /**
     * Identifies grammatical gender rule-breakers (e.g., Greek -ma/-pa/-ta masculine nouns,
     * stressed initial a- feminine nouns taking singular 'el', feminine -o nouns like 'la mano',
     * or masculine -a nouns like 'el día').
     */
    val isIrregularGender: Boolean
        get() {
            if (pos != PartOfSpeech.NOUN || article == null) return false
            val lower = lemma.lowercase()
            val hintLower = genderRuleHint.orEmpty().lowercase()
            if (hintLower.contains("exception") ||
                hintLower.contains("greek") ||
                hintLower.contains("irregular") ||
                hintLower.contains("rule-breaker") ||
                hintLower.contains("stressed a-")
            ) {
                return true
            }
            val endsWithA = lower.endsWith("a") || lower.endsWith("á")
            val endsWithO = lower.endsWith("o") || lower.endsWith("ó")
            return (article.gender == GrammaticalGender.MASCULINE && endsWithA) ||
                (article.gender == GrammaticalGender.FEMININE && endsWithO)
        }

    val reviewStage: ReviewStage
        get() = FsrsScheduler.stageFor(srsState)
}
