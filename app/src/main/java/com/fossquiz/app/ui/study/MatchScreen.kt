package com.fossquiz.app.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import com.fossquiz.app.ui.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun MatchRoute(
    repository: StudyRepository,
    source: StudySource,
    onBack: () -> Unit,
) {
    val vm = viewModel(key = "match-${source.key}") { SessionViewModel(repository, source) }
    var game by remember { mutableIntStateOf(0) }
    AppScaffold(title = vm.title.ifBlank { "Match" }, onBack = onBack) { padding ->
        when {
            !vm.ready -> LoadingBox(Modifier.padding(padding))
            vm.missing || vm.cards.size < 2 -> EmptyMessage(
                title = "Match needs two cards",
                body = if (vm.isDifficultMode) {
                    "You need at least two difficult words to play Match."
                } else {
                    "Add another vocabulary card, then pair them against the clock."
                },
                modifier = Modifier.padding(padding),
                actionLabel = "Back",
                onAction = onBack,
            )
            else -> MatchGame(
                cards = vm.cards,
                languageAName = vm.languageAName,
                languageBName = vm.languageBName,
                best = if (vm.isSingleSet) vm.bestMatchMillis else 0L,
                trackRecord = vm.isSingleSet,
                backLabel = if (vm.isSingleSet) "Back to set" else "Done",
                gameKey = game,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                onCardResult = { card, correct -> vm.recordCardResult(card, correct) },
                onFinished = { millis, cleanMatches, total ->
                    if (vm.isSingleSet) vm.saveBestMatch(millis)
                    vm.logStudySession(
                        mode = "match",
                        correctCount = cleanMatches,
                        totalCount = total,
                        durationSeconds = (millis / 1000L).coerceAtLeast(1L),
                    )
                },
                onReplay = { game++ },
                onDone = onBack,
            )
        }
    }
}

@Composable
private fun MatchGame(
    cards: List<CardEntity>,
    languageAName: String,
    languageBName: String,
    best: Long,
    trackRecord: Boolean,
    backLabel: String,
    gameKey: Int,
    modifier: Modifier,
    onCardResult: (CardEntity, Boolean) -> Unit,
    onFinished: (millis: Long, cleanMatches: Int, total: Int) -> Unit,
    onReplay: () -> Unit,
    onDone: () -> Unit,
) {
    val rounds = remember(cards.map { it.id }, gameKey) {
        splitMatchRounds(cards.shuffled(), maxPerRound = 5)
    }
    var roundIndex by remember(gameKey) { mutableIntStateOf(0) }
    val currentRoundCards = rounds.getOrNull(roundIndex) ?: emptyList()

    var activeA by remember(roundIndex, gameKey) {
        mutableStateOf(currentRoundCards.shuffled())
    }
    // Compare against activeA (not currentRoundCards) so rows truly don't align
    var activeB by remember(roundIndex, gameKey) {
        mutableStateOf(shuffleWithoutIdenticalPositions(activeA))
    }

    var selectedA by remember(roundIndex, gameKey) { mutableStateOf<String?>(null) }
    var selectedB by remember(roundIndex, gameKey) { mutableStateOf<String?>(null) }
    var wrongPair by remember(roundIndex, gameKey) { mutableStateOf<Pair<String, String>?>(null) }
    var missedCardIds by remember(gameKey) { mutableStateOf<Set<String>>(emptySet()) }

    val cardById = remember(cards) { cards.associateBy { it.id } }

    var startedAt by remember(gameKey) { mutableLongStateOf(System.currentTimeMillis()) }
    var now by remember(gameKey) { mutableLongStateOf(startedAt) }
    var finishedAt by remember(gameKey) { mutableStateOf<Long?>(null) }
    var saved by remember(gameKey) { mutableStateOf(false) }
    var wasRecord by remember(gameKey) { mutableStateOf(false) }
    val elapsed = (finishedAt ?: now) - startedAt

    val finished = finishedAt != null || roundIndex >= rounds.size

    fun handleAttempt(idA: String, idB: String) {
        if (idA == idB) {
            val matchedCard = cardById[idA]
            if (matchedCard != null && idA !in missedCardIds) {
                onCardResult(matchedCard, true)
            }
            val nextA = activeA.filter { it.id != idA }
            val nextB = activeB.filter { it.id != idA }
            activeA = nextA
            activeB = nextB
            selectedA = null
            selectedB = null
            if (nextA.isEmpty()) {
                val nextRound = roundIndex + 1
                if (nextRound >= rounds.size) {
                    finishedAt = System.currentTimeMillis()
                } else {
                    roundIndex = nextRound
                }
            }
        } else {
            wrongPair = idA to idB
            if (idA !in missedCardIds) {
                missedCardIds = missedCardIds + idA
                cardById[idA]?.let { onCardResult(it, false) }
            }
        }
    }

    LaunchedEffect(gameKey, finished) {
        if (finished) return@LaunchedEffect
        while (isActive) {
            now = System.currentTimeMillis()
            delay(100)
        }
    }

    LaunchedEffect(wrongPair) {
        if (wrongPair != null) {
            delay(400)
            wrongPair = null
            selectedA = null
            selectedB = null
        }
    }

    LaunchedEffect(finishedAt) {
        val doneAt = finishedAt ?: return@LaunchedEffect
        if (!saved) {
            val time = doneAt - startedAt
            wasRecord = trackRecord && (best == 0L || time < best)
            saved = true
            val cleanMatches = (cards.size - missedCardIds.size).coerceAtLeast(0)
            onFinished(time, cleanMatches, cards.size)
        }
    }

    if (finished) {
        val cleanMatches = (cards.size - missedCardIds.size).coerceAtLeast(0)
        Column(
            modifier = modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Cleared!", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
            Text("Time: ${formatDuration(elapsed)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "$cleanMatches of ${cards.size} matched cleanly",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (trackRecord) {
                Text(
                    when {
                        wasRecord -> "New personal best!"
                        best > 0 -> "Personal best: ${formatDuration(best)}"
                        else -> "Great work!"
                    },
                    color = if (wasRecord) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onReplay,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Play again")
            }
            OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text(backLabel)
            }
        }
        return
    }

    val totalPairs = cards.size
    val remainingPairs = rounds.drop(roundIndex + 1).sumOf { it.size } + activeA.size
    val completedPairs = totalPairs - remainingPairs
    val progress = if (totalPairs > 0) completedPairs.toFloat() / totalPairs else 0f

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Round ${roundIndex + 1} of ${rounds.size} \u2022 $completedPairs / $totalPairs",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatDuration(elapsed),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = languageAName.ifBlank { "Language A" },
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = languageBName.ifBlank { "Language B" },
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(activeA, key = { it.id }) { card ->
                    val isSelected = selectedA == card.id
                    val isWrong = wrongPair?.first == card.id

                    Surface(
                        onClick = {
                            if (wrongPair != null) return@Surface
                            if (selectedA == card.id) {
                                selectedA = null
                            } else {
                                selectedA = card.id
                                val partnerId = selectedB
                                if (partnerId != null) {
                                    handleAttempt(card.id, partnerId)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(76.dp)
                            .animateItem(),
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isWrong -> MaterialTheme.colorScheme.errorContainer
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected || isWrong) 2.dp else 1.dp,
                            color = when {
                                isWrong -> MaterialTheme.colorScheme.error
                                isSelected -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            },
                        ),
                        tonalElevation = if (isSelected) 4.dp else 1.dp,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = card.languageA,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isWrong -> MaterialTheme.colorScheme.onErrorContainer
                                    isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(activeB, key = { it.id }) { card ->
                    val isSelected = selectedB == card.id
                    val isWrong = wrongPair?.second == card.id

                    Surface(
                        onClick = {
                            if (wrongPair != null) return@Surface
                            if (selectedB == card.id) {
                                selectedB = null
                            } else {
                                selectedB = card.id
                                val partnerId = selectedA
                                if (partnerId != null) {
                                    handleAttempt(partnerId, card.id)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(76.dp)
                            .animateItem(),
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isWrong -> MaterialTheme.colorScheme.errorContainer
                            isSelected -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected || isWrong) 2.dp else 1.dp,
                            color = when {
                                isWrong -> MaterialTheme.colorScheme.error
                                isSelected -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            },
                        ),
                        tonalElevation = if (isSelected) 4.dp else 1.dp,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = card.languageB,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isWrong -> MaterialTheme.colorScheme.onErrorContainer
                                    isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shuffles items so that if list size > 1, no item shares the same index as [reference].
 */
private fun shuffleWithoutIdenticalPositions(reference: List<CardEntity>): List<CardEntity> {
    if (reference.size <= 1) return reference
    var shuffled = reference.shuffled()
    var attempts = 0
    while (attempts < 15 && shuffled.indices.any { shuffled[it].id == reference[it].id }) {
        shuffled = reference.shuffled()
        attempts++
    }
    if (shuffled.indices.any { shuffled[it].id == reference[it].id }) {
        // Deterministic rotation guarantees zero fixed points for size > 1
        shuffled = reference.drop(1) + reference.first()
    }
    return shuffled
}
