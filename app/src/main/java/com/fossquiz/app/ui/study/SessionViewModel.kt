package com.fossquiz.app.ui.study

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fossquiz.app.basics.BasicsLanguage
import com.fossquiz.app.basics.BasicsRepository
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.CardStatEntity
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.StudySessionEntity
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface StudySource {
    val key: String

    data class SingleSet(val setId: String) : StudySource {
        override val key: String = "set:$setId"
    }

    data class MultiSet(val setIds: List<String>) : StudySource {
        val normalizedIds: List<String> = setIds.distinct()
        override val key: String = "multi:${normalizedIds.sorted().joinToString(",")}"
    }

    data class DifficultWords(val filterSetId: String? = null) : StudySource {
        override val key: String = if (filterSetId.isNullOrBlank()) {
            "difficult:all"
        } else {
            "difficult:$filterSetId"
        }
    }

    data class Basics(
        val topicId: String,
        val fromLangCode: String,
        val toLangCode: String,
        val subGroupId: String? = null,
    ) : StudySource {
        override val key: String = "basics:$topicId:$fromLangCode:$toLangCode:${subGroupId ?: "all"}"
    }
}

class SessionViewModel(
    private val repository: StudyRepository,
    val source: StudySource,
) : ViewModel() {
    var title by mutableStateOf("")
        private set
    var subtitle by mutableStateOf<String?>(null)
        private set
    var languageAName by mutableStateOf("Language A")
        private set
    var languageBName by mutableStateOf("Language B")
        private set
    var cards by mutableStateOf<List<CardEntity>>(emptyList())
        private set
    var cardSetTitles by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var cardLanguageNames by mutableStateOf<Map<String, Pair<String, String>>>(emptyMap())
        private set
    var cardStats by mutableStateOf<Map<String, CardStatEntity>>(emptyMap())
        private set
    var bestMatchMillis by mutableLongStateOf(0L)
        private set
    var ready by mutableStateOf(false)
        private set
    var missing by mutableStateOf(false)
        private set
    var statusBanner by mutableStateOf<String?>(null)
        private set

    val isSingleSet: Boolean get() = source is StudySource.SingleSet
    val isMultiSet: Boolean get() = source is StudySource.MultiSet
    val isDifficultMode: Boolean get() = source is StudySource.DifficultWords
    val isBasicsMode: Boolean get() = source is StudySource.Basics
    val supportsCardStats: Boolean get() = source !is StudySource.Basics
    val hasMultipleSources: Boolean get() = isMultiSet || isDifficultMode

    val singleSetId: String? get() = (source as? StudySource.SingleSet)?.setId

    val historySetId: String
        get() = when (source) {
            is StudySource.SingleSet -> source.setId
            is StudySource.MultiSet -> "multi:${source.normalizedIds.sorted().joinToString(",")}"
            is StudySource.DifficultWords -> source.filterSetId ?: "difficult"
            is StudySource.Basics -> "basics:${source.topicId}:${source.fromLangCode}:${source.toLangCode}"
        }

    init {
        viewModelScope.launch {
            when (source) {
                is StudySource.SingleSet -> loadSingleSet(source.setId)
                is StudySource.MultiSet -> loadMultiSet(source.normalizedIds)
                is StudySource.DifficultWords -> loadDifficultWords(source.filterSetId)
                is StudySource.Basics -> loadBasics(source)
            }
            ready = true
        }
    }

    private suspend fun loadSingleSet(setId: String) {
        val set = repository.getSet(setId)
        if (set == null) {
            missing = true
            return
        }
        title = set.title
        languageAName = set.languageAName.ifBlank { "Language A" }
        languageBName = set.languageBName.ifBlank { "Language B" }
        bestMatchMillis = set.bestMatchMillis
        cardSetTitles = mapOf(set.id to set.title)
        cardLanguageNames = mapOf(set.id to (languageAName to languageBName))
        cards = repository.getCards(setId).filter {
            it.languageA.isNotBlank() && it.languageB.isNotBlank()
        }
        val statsList = repository.getDifficultCards(setOf(setId))
        cardStats = statsList.associate { it.card.id to it.stat }
    }

    private suspend fun loadMultiSet(setIds: List<String>) {
        val librarySets = repository.getSetsByIds(setIds)
        if (librarySets.isEmpty()) {
            missing = true
            return
        }
        title = when (librarySets.size) {
            1 -> librarySets.first().set.title
            2 -> "${librarySets[0].set.title} + ${librarySets[1].set.title}"
            else -> "${librarySets.size} units"
        }
        subtitle = "${librarySets.size} units combined"

        val distinctA = librarySets.map { it.set.languageAName.ifBlank { "Language A" } }.distinct()
        val distinctB = librarySets.map { it.set.languageBName.ifBlank { "Language B" } }.distinct()
        languageAName = distinctA.singleOrNull() ?: "Language A"
        languageBName = distinctB.singleOrNull() ?: "Language B"

        cardSetTitles = librarySets.associate { it.set.id to it.set.title }
        cardLanguageNames = librarySets.associate {
            it.set.id to (
                it.set.languageAName.ifBlank { "Language A" } to
                    it.set.languageBName.ifBlank { "Language B" }
                )
        }
        cards = librarySets.flatMap { lib ->
            lib.cards.filter { it.languageA.isNotBlank() && it.languageB.isNotBlank() }
        }
        val statsList = repository.getDifficultCards(librarySets.map { it.set.id }.toSet())
        cardStats = statsList.associate { it.card.id to it.stat }
    }

    private suspend fun loadDifficultWords(filterSetId: String?) {
        val filterSet = filterSetId?.let { setOf(it) }
        val difficultItems = repository.getDifficultCards(filterSet)
        if (filterSetId != null) {
            val set = repository.getSet(filterSetId)
            title = if (set != null) "Difficult · ${set.title}" else "Difficult Words"
        } else {
            title = "Difficult Words"
        }
        subtitle = "Words you missed often"

        val distinctA = difficultItems.map { it.languageAName }.distinct()
        val distinctB = difficultItems.map { it.languageBName }.distinct()
        languageAName = distinctA.singleOrNull() ?: "Language A"
        languageBName = distinctB.singleOrNull() ?: "Language B"

        cardSetTitles = difficultItems.associate { it.card.setId to it.setTitle }
        cardLanguageNames = difficultItems.associate {
            it.card.setId to (it.languageAName to it.languageBName)
        }
        cards = difficultItems.map { it.card }
        cardStats = difficultItems.associate { it.card.id to it.stat }
    }

    private fun loadBasics(basics: StudySource.Basics) {
        val from = BasicsLanguage.fromCode(basics.fromLangCode)
        val to = BasicsLanguage.fromCode(basics.toLangCode)
        val topic = BasicsRepository.topicById(basics.topicId, from, to)
        if (topic == null) {
            missing = true
            return
        }
        val subLabel = basics.subGroupId?.let { id ->
            topic.subGroups.firstOrNull { it.id == id }?.label
        }
        title = if (subLabel != null) "${topic.title} \u00b7 $subLabel" else topic.title
        subtitle = "${from.displayName} \u2192 ${to.displayName}"
        languageAName = from.displayName
        languageBName = to.displayName
        val loadedCards = BasicsRepository.cardsFor(basics.topicId, from, to, basics.subGroupId)
        val setKey = loadedCards.firstOrNull()?.setId ?: "basics:${basics.topicId}"
        cardSetTitles = mapOf(setKey to topic.title)
        cardLanguageNames = mapOf(setKey to (from.displayName to to.displayName))
        cards = loadedCards
        cardStats = emptyMap()
    }

    fun languageNamesFor(card: CardEntity?): Pair<String, String> {
        if (card == null) return languageAName to languageBName
        return cardLanguageNames[card.setId] ?: (languageAName to languageBName)
    }

    fun setTitleFor(card: CardEntity?): String? {
        if (card == null) return null
        return cardSetTitles[card.setId]
    }

    fun clearStatusBanner() {
        statusBanner = null
    }

    fun recordCardResult(card: CardEntity, correct: Boolean) {
        if (!supportsCardStats) return
        viewModelScope.launch {
            val previous = cardStats[card.id]
            val updated = repository.recordCardResult(card.id, card.setId, correct)
            cardStats = cardStats + (card.id to updated)
            when {
                previous?.isDifficult == true && !updated.isDifficult -> {
                    statusBanner = "Mastered \u201c${card.languageA}\u201d — removed from Difficult Words!"
                }
                previous?.isDifficult != true && updated.isDifficult -> {
                    statusBanner = "Added \u201c${card.languageA}\u201d to Difficult Words"
                }
            }
        }
    }

    fun recordBatchCardResults(results: List<Pair<CardEntity, Boolean>>) {
        if (!supportsCardStats || results.isEmpty()) return
        viewModelScope.launch {
            repository.recordBatchCardResults(
                results.map { (card, correct) -> Triple(card.id, card.setId, correct) },
            )
        }
    }

    fun toggleCardDifficult(card: CardEntity) {
        if (!supportsCardStats) return
        viewModelScope.launch {
            val currentlyDifficult = cardStats[card.id]?.isDifficult == true
            val next = !currentlyDifficult
            repository.setCardDifficult(card.id, card.setId, next)
            val existing = cardStats[card.id] ?: CardStatEntity(cardId = card.id, setId = card.setId)
            cardStats = cardStats + (
                card.id to existing.copy(
                    isDifficult = next,
                    consecutiveCorrect = if (next) 0 else existing.consecutiveCorrect,
                )
                )
            statusBanner = if (next) {
                "Added \u201c${card.languageA}\u201d to Difficult Words"
            } else {
                "Removed \u201c${card.languageA}\u201d from Difficult Words"
            }
        }
    }

    fun toggleStar(card: CardEntity) {
        if (!supportsCardStats) return
        viewModelScope.launch {
            val updated = card.copy(starred = !card.starred)
            repository.updateCard(updated)
            cards = cards.map { if (it.id == card.id) updated else it }
        }
    }

    fun saveBestMatch(millis: Long) {
        val id = singleSetId ?: return
        if (millis <= 0) return
        if (bestMatchMillis != 0L && millis >= bestMatchMillis) return
        bestMatchMillis = millis
        viewModelScope.launch { repository.setBestMatch(id, millis) }
    }

    fun logStudySession(
        mode: String,
        correctCount: Int,
        totalCount: Int,
        durationSeconds: Long = 0,
        sessionId: String = UUID.randomUUID().toString(),
    ): String {
        val score = if (totalCount > 0) (correctCount * 100) / totalCount else 0
        viewModelScope.launch {
            repository.logSession(
                StudySessionEntity(
                    id = sessionId,
                    setId = historySetId,
                    setTitle = title.ifBlank { "Vocabulary Set" },
                    mode = mode,
                    correctCount = correctCount,
                    totalCount = totalCount,
                    scorePercent = score,
                    timestamp = System.currentTimeMillis(),
                    durationSeconds = durationSeconds,
                ),
            )
        }
        return sessionId
    }

    fun updateSessionScore(sessionId: String, correctCount: Int, totalCount: Int) {
        val score = if (totalCount > 0) (correctCount * 100) / totalCount else 0
        viewModelScope.launch {
            repository.updateSessionScore(sessionId, correctCount, score)
        }
    }
}
