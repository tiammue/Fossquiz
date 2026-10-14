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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
    setId: String,
    onBack: () -> Unit,
) {
    val vm = viewModel(key = "match-$setId") { SessionViewModel(repository, setId) }
    var game by remember { mutableIntStateOf(0) }
    AppScaffold(title = vm.title.ifBlank { "Match" }, onBack = onBack) { padding ->
        when {
            !vm.ready -> LoadingBox(Modifier.padding(padding))
            vm.missing || vm.cards.size < 2 -> EmptyMessage(
                title = "Match needs two cards",
                body = "Add another vocabulary card, then pair them against the clock.",
                modifier = Modifier.padding(padding),
                actionLabel = "Back",
                onAction = onBack,
            )
            else -> MatchGame(
                cards = vm.cards,
                languageAName = vm.languageAName,
                languageBName = vm.languageBName,
                best = vm.bestMatchMillis,
                gameKey = game,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                onFinished = vm::saveBestMatch,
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
    gameKey: Int,
    modifier: Modifier,
    onFinished: (Long) -> Unit,
    onReplay: () -> Unit,
    onDone: () -> Unit,
) {
    // 5 cards per round so they fit comfortably on phone screens
    val rounds = remember(cards.map { it.id }, gameKey) { cards.shuffled().chunked(5) }
    var roundIndex by remember(gameKey) { mutableIntStateOf(0) }
    val currentRoundCards = rounds.getOrNull(roundIndex) ?: emptyList()

    // Left Column: Language A cards
    var activeA by remember(roundIndex, gameKey) {
        mutableStateOf(currentRoundCards.shuffled())
    }
    // Right Column: Language B cards (shuffled independently so positions don't align)
    var activeB by remember(roundIndex, gameKey) {
        mutableStateOf(shuffleWithoutIdenticalPositions(currentRoundCards))
    }

    var selectedA by remember(roundIndex, gameKey) { mutableStateOf<String?>(null) }
    var selectedB by remember(roundIndex, gameKey) { mutableStateOf<String?>(null) }
    var wrongPair by remember(roundIndex, gameKey) { mutableStateOf<Pair<String, String>?>(null) }

    var startedAt by remember(gameKey) { mutableLongStateOf(System.currentTimeMillis()) }
    var now by remember(gameKey) { mutableLongStateOf(startedAt) }
    var finishedAt by remember(gameKey) { mutableStateOf<Long?>(null) }
    var saved by remember(gameKey) { mutableStateOf(false) }
    var wasRecord by remember(gameKey) { mutableStateOf(false) }
    val elapsed = (finishedAt ?: now) - startedAt

    val finished = finishedAt != null || roundIndex >= rounds.size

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
            wasRecord = best == 0L || time < best
            saved = true
            onFinished(time)
        }
    }

    if (finished) {
        Column(
            modifier = modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Cleared! 🎉", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
            Text("Time: ${formatDuration(elapsed)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                when {
                    wasRecord -> "🏆 New best time!"
                    best > 0 -> "Personal best: ${formatDuration(best)}"
                    else -> "Great work!"
                },
                color = if (wasRecord) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
            )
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
                Text("Back to set")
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
        // Top stats bar: Round, completed count, and timer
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
                    text = "Round ${roundIndex + 1} of ${rounds.size} • $completedPairs / $totalPairs",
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

        // Column Headers: Language A on the left, Language B on the right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = languageAName.ifBlank { "Language A" },
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = languageBName.ifBlank { "Language B" },
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Two-column match layout: Language A on the left, Language B on the right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // LEFT COLUMN: Language A cards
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
                                    if (card.id == partnerId) {
                                        // Match! Remove pair so rest move up and take its place
                                        val nextA = activeA.filter { it.id != card.id }
                                        val nextB = activeB.filter { it.id != card.id }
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
                                        // Wrong match
                                        wrongPair = card.id to partnerId
                                    }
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

            // RIGHT COLUMN: Language B cards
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
                                    if (card.id == partnerId) {
                                        // Match! Remove pair so rest move up and take its place
                                        val nextA = activeA.filter { it.id != card.id }
                                        val nextB = activeB.filter { it.id != card.id }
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
                                        // Wrong match
                                        wrongPair = partnerId to card.id
                                    }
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
 * Shuffles items so that if list size > 1, no item shares the same index as the input list.
 */
private fun shuffleWithoutIdenticalPositions(cards: List<CardEntity>): List<CardEntity> {
    if (cards.size <= 1) return cards
    var shuffled = cards.shuffled()
    var attempts = 0
    while (attempts < 15 && shuffled.indices.any { shuffled[it].id == cards[it].id }) {
        shuffled = cards.shuffled()
        attempts++
    }
    return shuffled
}
