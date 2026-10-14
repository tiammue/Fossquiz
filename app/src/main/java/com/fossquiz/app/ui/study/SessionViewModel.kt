package com.fossquiz.app.ui.study

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.StudySessionEntity
import kotlinx.coroutines.launch
import java.util.UUID

class SessionViewModel(
    private val repository: StudyRepository,
    private val setId: String,
) : ViewModel() {
    var title by mutableStateOf("")
        private set
    var languageAName by mutableStateOf("Language A")
        private set
    var languageBName by mutableStateOf("Language B")
        private set
    var cards by mutableStateOf<List<CardEntity>>(emptyList())
        private set
    var bestMatchMillis by mutableLongStateOf(0L)
        private set
    var ready by mutableStateOf(false)
        private set
    var missing by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val set = repository.getSet(setId)
            if (set == null) {
                missing = true
                ready = true
                return@launch
            }
            title = set.title
            languageAName = set.languageAName.ifBlank { "Language A" }
            languageBName = set.languageBName.ifBlank { "Language B" }
            bestMatchMillis = set.bestMatchMillis
            cards = repository.getCards(setId).filter {
                it.languageA.isNotBlank() && it.languageB.isNotBlank()
            }
            ready = true
        }
    }

    fun toggleStar(card: CardEntity) {
        viewModelScope.launch {
            val updated = card.copy(starred = !card.starred)
            repository.updateCard(updated)
            cards = cards.map { if (it.id == card.id) updated else it }
        }
    }

    fun saveBestMatch(millis: Long) {
        if (millis <= 0) return
        if (bestMatchMillis != 0L && millis >= bestMatchMillis) return
        bestMatchMillis = millis
        viewModelScope.launch { repository.setBestMatch(setId, millis) }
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
                    setId = setId,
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
