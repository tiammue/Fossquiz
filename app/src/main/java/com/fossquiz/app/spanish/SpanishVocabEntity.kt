package com.fossquiz.app.spanish

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(
    tableName = "spanish_vocab",
    indices = [
        Index("frequencyRank"),
        Index("dueDate"),
        Index("sourceSetId"),
    ],
)
data class SpanishVocabEntity(
    @PrimaryKey val id: String,
    val pos: String,
    val article: String?,
    val lemma: String,
    val genderRuleHint: String?,
    val germanTranslation: String,
    val englishTranslation: String?,
    val isCognate: Boolean,
    val frequencyRank: Int,
    val exampleSpanish: String,
    val exampleClozeTarget: String,
    val exampleGerman: String,
    val exampleWordGlossesJson: String = "[]",
    val srsAlgorithm: String,
    val stability: Double,
    val difficulty: Double,
    val dueDate: String,
    val reps: Int,
    val lapses: Int,
    val sourceSetId: String? = null,
    val sourceSetTitle: String? = null,
    val contextNotes: String? = null,
    val updatedAt: Long = 0L,
) {
    fun toVocabItem(): VocabItem {
        val parsedPos = PartOfSpeech.entries.firstOrNull { it.wireValue == pos } ?: PartOfSpeech.NOUN
        val parsedArticle = SpanishArticle.fromText(article)
            ?: if (parsedPos == PartOfSpeech.NOUN) SpanishArticle.EL else null
        val parsedAlgo = SrsAlgorithm.entries.firstOrNull { it.wireValue == srsAlgorithm } ?: SrsAlgorithm.FSRS
        val glosses = runCatching {
            glossJson.decodeFromString<List<SentenceWordGloss>>(exampleWordGlossesJson)
        }.getOrDefault(emptyList())
        return VocabItem(
            id = id,
            pos = parsedPos,
            article = parsedArticle,
            lemma = lemma,
            genderRuleHint = genderRuleHint,
            germanTranslation = germanTranslation,
            englishTranslation = englishTranslation,
            isCognate = isCognate,
            frequencyRank = frequencyRank,
            exampleSentence = ExampleSentence(
                spanish = exampleSpanish,
                clozeTarget = exampleClozeTarget,
                german = exampleGerman,
                wordGlosses = glosses,
            ),
            srsState = SrsState(
                algorithm = parsedAlgo,
                stability = stability,
                difficulty = difficulty,
                dueDate = dueDate,
                reps = reps,
                lapses = lapses,
            ),
            sourceSetId = sourceSetId,
            sourceSetTitle = sourceSetTitle,
            contextNotes = contextNotes,
        )
    }

    companion object {
        private val glossJson = Json { ignoreUnknownKeys = true }

        fun fromVocabItem(item: VocabItem, updatedAt: Long = 0L): SpanishVocabEntity = SpanishVocabEntity(
            id = item.id,
            pos = item.pos.wireValue,
            article = item.article?.text,
            lemma = item.lemma,
            genderRuleHint = item.genderRuleHint,
            germanTranslation = item.germanTranslation,
            englishTranslation = item.englishTranslation,
            isCognate = item.isCognate,
            frequencyRank = item.frequencyRank,
            exampleSpanish = item.exampleSentence.spanish,
            exampleClozeTarget = item.exampleSentence.clozeTarget,
            exampleGerman = item.exampleSentence.german,
            exampleWordGlossesJson = glossJson.encodeToString(item.exampleSentence.wordGlosses),
            srsAlgorithm = item.srsState.algorithm.wireValue,
            stability = item.srsState.stability,
            difficulty = item.srsState.difficulty,
            dueDate = item.srsState.dueDate,
            reps = item.srsState.reps,
            lapses = item.srsState.lapses,
            sourceSetId = item.sourceSetId,
            sourceSetTitle = item.sourceSetTitle,
            contextNotes = item.contextNotes,
            updatedAt = updatedAt,
        )
    }
}
