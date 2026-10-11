package com.fossquiz.app.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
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

private data class Tile(val key: String, val pairId: String, val label: String)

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
    best: Long,
    gameKey: Int,
    modifier: Modifier,
    onFinished: (Long) -> Unit,
    onReplay: () -> Unit,
    onDone: () -> Unit,
) {
    val rounds = remember(cards.map { it.id }, gameKey) { buildRounds(cards) }
    var roundIndex by remember(gameKey) { mutableIntStateOf(0) }
    var matched by remember(gameKey) { mutableStateOf(setOf<String>()) }
    var selected by remember(gameKey) { mutableStateOf<Tile?>(null) }
    var wrong by remember(gameKey) { mutableStateOf<Pair<String, String>?>(null) }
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
    LaunchedEffect(wrong) {
        if (wrong != null) {
            delay(450)
            wrong = null
            selected = null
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
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Text("Cleared", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
            Text("Time ${formatDuration(elapsed)}", style = MaterialTheme.typography.headlineSmall)
            Text(
                when {
                    wasRecord -> "New best time"
                    best > 0 -> "Best ${formatDuration(best)}"
                    else -> "Nice clear"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onReplay, modifier = Modifier.fillMaxWidth()) { Text("Play again") }
            OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Back to set") }
        }
        return
    }

    val round = rounds[roundIndex]
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Round ${roundIndex + 1} of ${rounds.size} · ${formatDuration(elapsed)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (best > 0) {
            Text("Best ${formatDuration(best)}", style = MaterialTheme.typography.bodyMedium)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(round, key = { it.key }) { tile ->
                val gone = tile.pairId in matched
                val isSelected = selected?.key == tile.key || wrong?.first == tile.key || wrong?.second == tile.key
                val isWrong = wrong?.first == tile.key || wrong?.second == tile.key
                if (gone) {
                    Box(Modifier.height(104.dp))
                } else {
                    Surface(
                        onClick = {
                            if (wrong != null || tile.pairId in matched) return@Surface
                            val first = selected
                            if (first == null) {
                                selected = tile
                            } else if (first.key == tile.key) {
                                selected = null
                            } else if (first.pairId == tile.pairId) {
                                val nextMatched = matched + tile.pairId
                                matched = nextMatched
                                selected = null
                                val pairCount = round.map { it.pairId }.distinct().size
                                if (nextMatched.size == pairCount) {
                                    matched = emptySet()
                                    val next = roundIndex + 1
                                    if (next >= rounds.size) {
                                        finishedAt = System.currentTimeMillis()
                                        roundIndex = next
                                    } else {
                                        roundIndex = next
                                    }
                                }
                            } else {
                                wrong = first.key to tile.key
                            }
                        },
                        modifier = Modifier.height(104.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = when {
                            isWrong -> MaterialTheme.colorScheme.errorContainer
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    ) {
                        Box(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                tile.label,
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildRounds(cards: List<CardEntity>): List<List<Tile>> {
    return cards.shuffled().chunked(6).map { group ->
        group.flatMap { card ->
            listOf(
                Tile(key = "t-${card.id}", pairId = card.id, label = card.languageA),
                Tile(key = "d-${card.id}", pairId = card.id, label = card.languageB),
            )
        }.shuffled()
    }
}
