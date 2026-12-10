package com.fossquiz.app.ui.set

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.CardStatEntity
import com.fossquiz.app.data.FlashcardProgressManager
import com.fossquiz.app.data.StudyMistakesManager
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.StudySessionEntity
import com.fossquiz.app.data.StudySetEntity
import com.fossquiz.app.data.VocabCard
import com.fossquiz.app.data.VocabJson
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.ConfirmDialog
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import com.fossquiz.app.ui.ModeCard
import com.fossquiz.app.ui.VocabRow
import com.fossquiz.app.ui.formatDuration
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SetDetails(
    val set: StudySetEntity?,
    val cards: List<CardEntity>,
    val history: List<StudySessionEntity>,
    val stats: Map<String, CardStatEntity>,
    val loaded: Boolean,
)

class SetViewModel(
    private val repository: StudyRepository,
    private val setId: String,
) : ViewModel() {
    val details: StateFlow<SetDetails> = combine(
        repository.observeSet(setId),
        repository.observeCards(setId),
        repository.observeHistory(setId),
        repository.observeCardStatsForSet(setId),
    ) { set, cards, history, stats ->
        SetDetails(set = set, cards = cards, history = history, stats = stats, loaded = true)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SetDetails(null, emptyList(), emptyList(), emptyMap(), false),
    )

    fun toggleDifficult(card: CardEntity, currentlyDifficult: Boolean) {
        viewModelScope.launch {
            repository.setCardDifficult(card.id, card.setId, !currentlyDifficult)
        }
    }

    fun delete(onDeleted: () -> Unit, onError: () -> Unit) {
        viewModelScope.launch {
            try {
                repository.deleteSet(setId)
                onDeleted()
            } catch (_: Exception) {
                onError()
            }
        }
    }
}

@Composable
fun SetRoute(
    repository: StudyRepository,
    setId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onFlashcards: () -> Unit,
    onFlashcardsMissed: () -> Unit = onFlashcards,
    onDifficultWords: () -> Unit = {},
    onLearn: () -> Unit,
    onMatch: () -> Unit,
    onTest: () -> Unit,
    onHistory: () -> Unit,
) {
    val vm = viewModel(key = "set-$setId") { SetViewModel(repository, setId) }
    val details by vm.details.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val set = details.set
    val cards = details.cards
    val playable = cards.count { it.languageA.isNotBlank() && it.languageB.isNotBlank() }

    AppScaffold(
        title = set?.title ?: "Set",
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            if (set != null) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit vocabulary")
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Set actions")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Study history") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onHistory()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Edit vocabulary") },
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Copy JSON") },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                copyJson(context, set, cards)
                                scope.launch { snackbar.showSnackbar("JSON copied") }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                val shared = shareJson(context, set, cards)
                                if (!shared) {
                                    scope.launch { snackbar.showSnackbar("Nothing on this phone can share that.") }
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                confirmDelete = true
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (!details.loaded) {
            LoadingBox(Modifier.padding(padding))
            return@AppScaffold
        }
        if (set == null) {
            EmptyMessage(
                title = "Set not found",
                body = "It may have been deleted.",
                modifier = Modifier.padding(padding),
                actionLabel = "Back to sets",
                onAction = onBack,
            )
            return@AppScaffold
        }
        SetBody(
            padding = padding,
            set = set,
            cards = cards,
            history = details.history,
            stats = details.stats,
            playable = playable,
            onEdit = onEdit,
            onHistory = onHistory,
            onFlashcards = onFlashcards,
            onFlashcardsMissed = onFlashcardsMissed,
            onDifficultWords = onDifficultWords,
            onToggleDifficult = { card, isDifficult ->
                vm.toggleDifficult(card, isDifficult)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(
                        if (!isDifficult) "Added \u201c${card.languageA}\u201d to Difficult Words"
                        else "Removed \u201c${card.languageA}\u201d from Difficult Words",
                    )
                }
            },
            onLearn = onLearn,
            onMatch = onMatch,
            onTest = onTest,
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this set?",
            body = "The vocabulary in \u201c${set?.title ?: "this set"}\u201d will be removed from this device.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                vm.delete(
                    onDeleted = onBack,
                    onError = {
                        scope.launch { snackbar.showSnackbar("Couldn't delete that set.") }
                    },
                )
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun SetBody(
    padding: PaddingValues,
    set: StudySetEntity,
    cards: List<CardEntity>,
    history: List<StudySessionEntity>,
    stats: Map<String, CardStatEntity>,
    playable: Int,
    onEdit: () -> Unit,
    onHistory: () -> Unit,
    onFlashcards: () -> Unit,
    onFlashcardsMissed: () -> Unit,
    onDifficultWords: () -> Unit,
    onToggleDifficult: (CardEntity, Boolean) -> Unit,
    onLearn: () -> Unit,
    onMatch: () -> Unit,
    onTest: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }

    // Refresh SharedPreferences-backed progress whenever returning from study screens
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cardIds = remember(cards) { cards.map { it.id } }
    val validCardIds = remember(cards) { cards.map { it.id }.toSet() }

    val activeFlashcardProgress = remember(set.id, cardIds, resumeTick) {
        FlashcardProgressManager.loadProgress(context, set.id, cardIds)
    }

    val missedInLast2Runs = remember(set.id, validCardIds, resumeTick) {
        StudyMistakesManager.getMistakesInLastRuns(context, set.id, 2, validCardIds)
    }

    val difficultCount = remember(cards, stats) {
        cards.count { stats[it.id]?.isDifficult == true }
    }

    var vocabQuery by remember(set.id) { mutableStateOf("") }
    var filterDifficultOnly by remember(set.id) { mutableStateOf(false) }
    var confirmResetProgress by remember { mutableStateOf(false) }

    val effectiveFilterDifficult = filterDifficultOnly && difficultCount > 0
    val filteredCards = remember(cards, stats, vocabQuery, effectiveFilterDifficult) {
        val needle = vocabQuery.trim()
        cards.filter { card ->
            (!effectiveFilterDifficult || stats[card.id]?.isDifficult == true) &&
                (
                    needle.isEmpty() ||
                        card.languageA.contains(needle, ignoreCase = true) ||
                        card.languageB.contains(needle, ignoreCase = true) ||
                        card.notes.contains(needle, ignoreCase = true)
                    )
        }
    }

    val canStudy = playable > 0
    val canMatch = playable > 1
    val labelA = set.languageAName.ifBlank { "Language A" }
    val labelB = set.languageBName.ifBlank { "Language B" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = padding.calculateTopPadding(),
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            if (set.description.isNotBlank()) {
                Text(set.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val meta = buildString {
                append(if (cards.size == 1) "1 card" else "${cards.size} cards")
                append(" \u00b7 $labelA \u2194 $labelB")
                if (set.bestMatchMillis > 0) append(" \u00b7 Best match ${formatDuration(set.bestMatchMillis)}")
            }
            Text(
                meta,
                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        "Edit",
                        modifier = Modifier.padding(start = 6.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(onClick = onHistory, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        "History",
                        modifier = Modifier.padding(start = 6.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // In-progress flashcards resume banner
        if (activeFlashcardProgress != null && (activeFlashcardProgress.index > 0 || activeFlashcardProgress.correctIds.isNotEmpty() || activeFlashcardProgress.incorrectIds.isNotEmpty())) {
            val totalInDeck = activeFlashcardProgress.order.size
            val answered = activeFlashcardProgress.correctIds.size + activeFlashcardProgress.incorrectIds.size
            val currentPos = (activeFlashcardProgress.index + 1).coerceAtMost(totalInDeck)
            val pct = if (totalInDeck > 0) ((answered.coerceAtLeast(activeFlashcardProgress.index) * 100) / totalInDeck).coerceIn(0, 100) else 0

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Flashcards In Progress",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "Card $currentPos of $totalInDeck ($pct%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (answered.coerceAtLeast(activeFlashcardProgress.index).toFloat() / totalInDeck.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        "\u2713 ${activeFlashcardProgress.correctIds.size} right",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                ) {
                                    Text(
                                        "\u2717 ${activeFlashcardProgress.incorrectIds.size} wrong",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { confirmResetProgress = true },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.RestartAlt,
                                        contentDescription = "Reset flashcard progress",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Button(
                                    onClick = onFlashcards,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Resume", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dedicated Difficult Words practice card for this set
        if (difficultCount > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Filled.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    "Difficult Words",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            Text(
                                if (difficultCount == 1) {
                                    "1 word you missed often in this set"
                                } else {
                                    "$difficultCount words you missed often in this set"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                            )
                        }
                        Button(
                            onClick = onDifficultWords,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) {
                            Text("Practice ($difficultCount)", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        } else if (missedInLast2Runs.isNotEmpty()) {
            // Fallback quick review of recent misses even before a word hits 2+ fails
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "Review Recent Misses",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                "${missedInLast2Runs.size} ${if (missedInLast2Runs.size == 1) "word" else "words"} missed in recent runs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                            )
                        }
                        Button(
                            onClick = onFlashcardsMissed,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) {
                            Text("Practice (${missedInLast2Runs.size})", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            val latest = history.first()
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Last practice: ${latest.mode.replaceFirstChar { it.uppercase() }}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${latest.scorePercent}% score (${latest.correctCount}/${latest.totalCount} cards)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "${history.size} ${if (history.size == 1) "session" else "sessions"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeCard(
                    title = "Flashcards",
                    subtitle = "Flip each card",
                    icon = Icons.Filled.Style,
                    enabled = canStudy,
                    onClick = onFlashcards,
                    modifier = Modifier.weight(1f),
                )
                ModeCard(
                    title = "Learn",
                    subtitle = "Practice with feedback",
                    icon = Icons.Filled.School,
                    enabled = canStudy,
                    onClick = onLearn,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeCard(
                    title = "Match",
                    subtitle = if (canMatch) "Pair cards fast" else "Needs 2 cards",
                    icon = Icons.Filled.GridView,
                    enabled = canMatch,
                    onClick = onMatch,
                    modifier = Modifier.weight(1f),
                )
                ModeCard(
                    title = "Test",
                    subtitle = "Check what stuck",
                    icon = Icons.Filled.Quiz,
                    enabled = canStudy,
                    onClick = onTest,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Text(
                "Vocabulary",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif,
            )
            Text(
                "$labelA \u00b7 $labelB \u00b7 Notes (tap flame to flag difficult)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (cards.size >= 6) {
                OutlinedTextField(
                    value = vocabQuery,
                    onValueChange = { vocabQuery = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    singleLine = true,
                    placeholder = { Text("Filter cards in this set") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (vocabQuery.isNotEmpty()) {
                            IconButton(onClick = { vocabQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear filter")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                )
            }
            if (difficultCount > 0) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !effectiveFilterDifficult,
                        onClick = { filterDifficultOnly = false },
                        label = { Text("All (${cards.size})") },
                    )
                    FilterChip(
                        selected = effectiveFilterDifficult,
                        onClick = { filterDifficultOnly = !filterDifficultOnly },
                        label = { Text("Difficult ($difficultCount)") },
                    )
                }
            }
        }
        if (cards.isEmpty()) {
            item {
                Text(
                    "No cards yet. Tap Edit above to add some.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        } else if (filteredCards.isEmpty()) {
            item {
                Text(
                    "No cards match that filter.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        } else {
            items(filteredCards, key = { it.id }) { card ->
                val stat = stats[card.id]
                val isDifficult = stat?.isDifficult == true
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = if (isDifficult) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            VocabRow(
                                languageA = card.languageA,
                                languageB = card.languageB,
                                notes = card.notes,
                            )
                            if (stat != null && stat.failCount > 0) {
                                Text(
                                    text = "Missed ${stat.failCount}\u00d7" +
                                        if (isDifficult) " \u00b7 In Difficult Words" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDifficult) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                )
                            }
                        }
                        IconButton(onClick = { onToggleDifficult(card, isDifficult) }) {
                            Icon(
                                imageVector = if (isDifficult) Icons.Filled.LocalFireDepartment else Icons.Outlined.LocalFireDepartment,
                                contentDescription = if (isDifficult) "Remove from difficult words" else "Add to difficult words",
                                tint = if (isDifficult) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmResetProgress) {
        ConfirmDialog(
            title = "Restart flashcards?",
            body = "This clears your saved mid-deck position for \u201c${set.title}\u201d so you start from card 1 next time.",
            confirmLabel = "Restart",
            destructive = false,
            onConfirm = {
                confirmResetProgress = false
                FlashcardProgressManager.clearProgress(context, set.id)
                resumeTick++
            },
            onDismiss = { confirmResetProgress = false },
        )
    }
}

private fun jsonFor(set: StudySetEntity, cards: List<CardEntity>): String {
    return VocabJson.export(
        title = set.title,
        description = set.description,
        cards = cards.map {
            VocabCard(
                languageA = it.languageA,
                languageB = it.languageB,
                notes = it.notes,
            )
        },
        languageAName = set.languageAName,
        languageBName = set.languageBName,
    )
}

private fun copyJson(context: Context, set: StudySetEntity, cards: List<CardEntity>) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Fossquiz vocabulary", jsonFor(set, cards)))
}

private fun shareJson(context: Context, set: StudySetEntity, cards: List<CardEntity>): Boolean {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        putExtra(Intent.EXTRA_TEXT, jsonFor(set, cards))
        type = "application/json"
    }
    return try {
        context.startActivity(Intent.createChooser(sendIntent, "Share \u201c${set.title}\u201d"))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
