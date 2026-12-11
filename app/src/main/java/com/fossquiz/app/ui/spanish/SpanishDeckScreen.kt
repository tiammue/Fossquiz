package com.fossquiz.app.ui.spanish

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.spanish.DailySessionPlan
import com.fossquiz.app.spanish.FsrsScheduler
import com.fossquiz.app.spanish.ReviewStage
import com.fossquiz.app.spanish.SessionConfig
import com.fossquiz.app.spanish.SessionQueueBuilder
import com.fossquiz.app.spanish.SpanishVocabRepository
import com.fossquiz.app.spanish.VocabItem
import com.fossquiz.app.spanish.rememberSpanishTts
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.ConfirmDialog
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

data class SpanishDeckState(
    val loaded: Boolean = false,
    val items: List<VocabItem> = emptyList(),
    val dailyPlan: DailySessionPlan = DailySessionPlan(emptyList(), emptyList(), 0, 0),
)

class SpanishDeckViewModel(
    private val repository: SpanishVocabRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SpanishDeckState())
    val state: StateFlow<SpanishDeckState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            repository.observeItems().collect { items ->
                val plan = SessionQueueBuilder.buildDailySession(
                    allItems = items,
                    now = Instant.now(),
                    config = SessionConfig(maxDueCards = 20, maxNewCards = 8),
                )
                _state.value = SpanishDeckState(
                    loaded = true,
                    items = items,
                    dailyPlan = plan,
                )
            }
        }
    }

    fun resetProgress(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.resetDeckProgress()
            onDone()
        }
    }
}

private enum class DeckFilter(val label: String) {
    ALL("All"),
    DUE("Due"),
    NEW("New"),
    STAGE_1("Stage 1"),
    STAGE_2("Stage 2"),
    STAGE_3("Stage 3"),
    COGNATES("Cognates"),
    RULE_BREAKERS("Rule-breakers"),
}

@Composable
fun SpanishDeckRoute(
    repository: SpanishVocabRepository,
    onBack: () -> Unit,
    onStartReview: (practiceAhead: Boolean) -> Unit,
) {
    val vm = viewModel(key = "spanish-srs-deck") { SpanishDeckViewModel(repository) }
    val state by vm.state.collectAsState()
    val tts = rememberSpanishTts()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DeckFilter.ALL) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    val now = remember(state.items) { Instant.now() }
    val filteredItems = remember(state.items, query, filter, now) {
        val needle = query.trim()
        state.items.filter { item ->
            val matchesQuery = needle.isEmpty() ||
                item.displaySpanish.contains(needle, ignoreCase = true) ||
                item.germanTranslation.contains(needle, ignoreCase = true) ||
                item.englishTranslation.orEmpty().contains(needle, ignoreCase = true) ||
                item.genderRuleHint.orEmpty().contains(needle, ignoreCase = true)
            val matchesFilter = when (filter) {
                DeckFilter.ALL -> true
                DeckFilter.DUE -> FsrsScheduler.isDue(item.srsState, now)
                DeckFilter.NEW -> item.srsState.reps == 0
                DeckFilter.STAGE_1 -> item.reviewStage == ReviewStage.STAGE_1_ARTICLE_RECOGNITION
                DeckFilter.STAGE_2 -> item.reviewStage == ReviewStage.STAGE_2_CONTEXTUAL_CLOZE
                DeckFilter.STAGE_3 -> item.reviewStage == ReviewStage.STAGE_3_FREE_PRODUCTION
                DeckFilter.COGNATES -> item.isCognate
                DeckFilter.RULE_BREAKERS -> item.isIrregularGender
            }
            matchesQuery && matchesFilter
        }
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Reset Spanish SRS progress?",
            body = "All 20 nouns will return to Stage 1 as unseen cards sorted by frequency rank.",
            confirmLabel = "Reset",
            destructive = true,
            onConfirm = {
                confirmReset = false
                vm.resetProgress {
                    scope.launch { snackbar.showSnackbar("Spanish SRS deck reset") }
                }
            },
            onDismiss = { confirmReset = false },
        )
    }

    AppScaffold(
        title = "Spanish SRS (DE \u2192 ES)",
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Deck options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Reset SRS progress") },
                        leadingIcon = { Icon(Icons.Filled.RestartAlt, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            confirmReset = true
                        },
                    )
                }
            }
        },
    ) { padding ->
        if (!state.loaded) {
            LoadingBox(Modifier.padding(padding))
            return@AppScaffold
        }

        val stage1Count = state.items.count { it.reviewStage == ReviewStage.STAGE_1_ARTICLE_RECOGNITION }
        val stage2Count = state.items.count { it.reviewStage == ReviewStage.STAGE_2_CONTEXTUAL_CLOZE }
        val stage3Count = state.items.count { it.reviewStage == ReviewStage.STAGE_3_FREE_PRODUCTION }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                DailySessionOverviewCard(
                    plan = state.dailyPlan,
                    stage1Count = stage1Count,
                    stage2Count = stage2Count,
                    stage3Count = stage3Count,
                    onStartDaily = { onStartReview(false) },
                    onPracticeAhead = { onStartReview(true) },
                )
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search Spanish, German, or gender rules") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DeckFilter.entries) { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option.label) },
                        )
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item {
                    EmptyMessage(
                        title = "No matching words",
                        body = "Try another filter or clear your search query.",
                        actionLabel = "Show all",
                        onAction = {
                            query = ""
                            filter = DeckFilter.ALL
                        },
                    )
                }
            } else {
                items(filteredItems, key = { it.id }) { item ->
                    VocabDeckRowCard(
                        item = item,
                        now = now,
                        onSpeak = { tts.speak(item.displaySpanish) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DailySessionOverviewCard(
    plan: DailySessionPlan,
    stage1Count: Int,
    stage2Count: Int,
    stage3Count: Int,
    onStartDaily: () -> Unit,
    onPracticeAhead: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Daily FSRS Session",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Capped at 20 due + 8 new (~10\u201315 min) \u00b7 New cards by frequency rank",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile(
                    label = "Due Today",
                    value = "${plan.dueCards.size}",
                    sub = if (plan.totalDueAvailable > plan.dueCards.size) "${plan.totalDueAvailable} total" else "Ready",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "New Queue",
                    value = "${plan.newCards.size}",
                    sub = "${plan.totalNewAvailable} unseen",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Stages",
                    value = "$stage1Count/$stage2Count/$stage3Count",
                    sub = "S1 / S2 / S3",
                    modifier = Modifier.weight(1f),
                )
            }

            if (plan.totalSessionCards > 0) {
                Button(
                    onClick = onStartDaily,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start Daily Review (${plan.totalSessionCards} cards)")
                }
            } else {
                Text(
                    text = "All caught up for today! You can practice ahead anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium,
                )
                OutlinedButton(
                    onClick = onPracticeAhead,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Practice Ahead (10 cards)")
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun VocabDeckRowCard(
    item: VocabItem,
    now: Instant,
    onSpeak: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpanishVocabTerm(
                    item = item,
                    textStyle = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onSpeak, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Listen to ${item.displaySpanish}",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildString {
                        append(item.germanTranslation)
                        if (!item.englishTranslation.isNullOrBlank()) {
                            append(" \u00b7 ")
                            append(item.englishTranslation)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "#${item.frequencyRank}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!item.genderRuleHint.isNullOrBlank()) {
                Text(
                    text = item.genderRuleHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = "${item.exampleSentence.spanish}  \u2022  ${item.exampleSentence.german}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SentenceWordBreakdown(
                glosses = item.exampleSentence.wordGlosses,
                promptLanguage = GlossPromptLanguage.SPANISH_TO_GERMAN,
                isRevealed = true,
                resetKey = item.id,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StageBadge(stage = item.reviewStage)
                Text(
                    text = formatDueStatus(item, now),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (FsrsScheduler.isDue(item.srsState, now)) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

private fun formatDueStatus(item: VocabItem, now: Instant): String {
    if (item.srsState.reps <= 0) return "New \u00b7 S 0d"
    val stabilityStr = "S ${"%.1f".format(item.srsState.stability)}d"
    val due = runCatching { Instant.parse(item.srsState.dueDate) }.getOrNull() ?: return "Due now \u00b7 $stabilityStr"
    if (!due.isAfter(now)) return "Due now \u00b7 $stabilityStr"
    val hours = Duration.between(now, due).toHours()
    val dueLabel = when {
        hours < 24 -> "Due in ${hours.coerceAtLeast(1)}h"
        else -> "Due in ${(hours / 24)}d"
    }
    return "$dueLabel \u00b7 $stabilityStr"
}
