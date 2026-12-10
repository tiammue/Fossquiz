package com.fossquiz.app.ui.difficult

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.DifficultCardItem
import com.fossquiz.app.data.DifficultWordsPolicy
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.ConfirmDialog
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import com.fossquiz.app.ui.ModeCard
import com.fossquiz.app.ui.VocabRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DifficultWordsState(
    val loaded: Boolean = false,
    val allItems: List<DifficultCardItem> = emptyList(),
    val selectedSetId: String? = null,
) {
    val filteredItems: List<DifficultCardItem>
        get() = if (selectedSetId == null) allItems else allItems.filter { it.card.setId == selectedSetId }

    val availableSets: List<Pair<String, String>>
        get() = allItems.map { it.card.setId to it.setTitle }.distinctBy { it.first }
}

class DifficultWordsViewModel(
    private val repository: StudyRepository,
    initialSetId: String? = null,
) : ViewModel() {
    private val _selectedSetId = MutableStateFlow(initialSetId)

    val state: StateFlow<DifficultWordsState> = combine(
        repository.observeDifficultCards(null),
        _selectedSetId,
    ) { items, selectedSetId ->
        // If a filtered set no longer has difficult words, fall back to All
        val effectiveFilter = selectedSetId?.takeIf { id -> items.any { it.card.setId == id } }
        DifficultWordsState(
            loaded = true,
            allItems = items,
            selectedSetId = effectiveFilter,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        DifficultWordsState(selectedSetId = initialSetId),
    )

    fun selectSet(setId: String?) {
        _selectedSetId.value = setId
    }

    fun markMastered(item: DifficultCardItem) {
        viewModelScope.launch {
            repository.setCardDifficult(item.card.id, item.card.setId, false)
        }
    }

    fun restoreDifficult(item: DifficultCardItem) {
        viewModelScope.launch {
            repository.setCardDifficult(item.card.id, item.card.setId, true)
        }
    }

    fun clearList(setId: String?) {
        viewModelScope.launch {
            repository.clearDifficultWords(setId)
        }
    }
}

@Composable
fun DifficultWordsRoute(
    repository: StudyRepository,
    initialSetId: String? = null,
    onBack: () -> Unit,
    onFlashcards: (filterSetId: String?) -> Unit,
    onLearn: (filterSetId: String?) -> Unit,
    onMatch: (filterSetId: String?) -> Unit,
    onTest: (filterSetId: String?) -> Unit,
) {
    val vm = viewModel(key = "difficult-${initialSetId ?: "all"}") {
        DifficultWordsViewModel(repository, initialSetId)
    }
    val state by vm.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }

    val activeItems = state.filteredItems
    val canStudy = activeItems.isNotEmpty()
    val canMatch = activeItems.size >= 2

    AppScaffold(
        title = "Difficult Words",
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            if (activeItems.isNotEmpty()) {
                IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear difficult words")
                }
            }
        },
    ) { padding ->
        if (!state.loaded) {
            LoadingBox(Modifier.padding(padding))
            return@AppScaffold
        }

        if (state.allItems.isEmpty()) {
            EmptyMessage(
                title = "No difficult words yet",
                body = "Words you miss ${DifficultWordsPolicy.FAIL_THRESHOLD} or more times while studying are automatically collected here for focused practice. You can also flag any word manually from a set.",
                modifier = Modifier.padding(padding),
                actionLabel = "Back to sets",
                onAction = onBack,
            )
            return@AppScaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Summary banner
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (activeItems.size == 1) {
                                    "1 word needs extra practice"
                                } else {
                                    "${activeItems.size} words need extra practice"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "Get a word right ${DifficultWordsPolicy.GRADUATION_STREAK} times in a row to graduate it off this list.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }

            // Filter by unit when difficult words come from multiple sets
            if (state.availableSets.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = state.selectedSetId == null,
                                onClick = { vm.selectSet(null) },
                                label = { Text("All units (${state.allItems.size})") },
                            )
                        }
                        items(state.availableSets, key = { it.first }) { (setId, setTitle) ->
                            val count = state.allItems.count { it.card.setId == setId }
                            FilterChip(
                                selected = state.selectedSetId == setId,
                                onClick = {
                                    vm.selectSet(if (state.selectedSetId == setId) null else setId)
                                },
                                label = {
                                    Text(
                                        "$setTitle ($count)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Dedicated Practice Modes
            item {
                Text(
                    "Practice Difficult Words",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ModeCard(
                        title = "Flashcards",
                        subtitle = "Drill & graduate words",
                        icon = Icons.Filled.Style,
                        enabled = canStudy,
                        onClick = { onFlashcards(state.selectedSetId) },
                        modifier = Modifier.weight(1f),
                    )
                    ModeCard(
                        title = "Learn",
                        subtitle = "Adaptive retry drill",
                        icon = Icons.Filled.School,
                        enabled = canStudy,
                        onClick = { onLearn(state.selectedSetId) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ModeCard(
                        title = "Match",
                        subtitle = if (canMatch) "Pair hard words fast" else "Needs 2 words",
                        icon = Icons.Filled.GridView,
                        enabled = canMatch,
                        onClick = { onMatch(state.selectedSetId) },
                        modifier = Modifier.weight(1f),
                    )
                    ModeCard(
                        title = "Test",
                        subtitle = "Quiz your weak spots",
                        icon = Icons.Filled.Quiz,
                        enabled = canStudy,
                        onClick = { onTest(state.selectedSetId) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Word list header
            item {
                Text(
                    "Words in this list (${activeItems.size})",
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            items(activeItems, key = { it.card.id }) { item ->
                DifficultWordRow(
                    item = item,
                    showSetTitle = state.selectedSetId == null && state.availableSets.size > 1,
                    onMarkMastered = {
                        vm.markMastered(item)
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            val res = snackbar.showSnackbar(
                                message = "Marked \u201c${item.card.languageA}\u201d as mastered",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                vm.restoreDifficult(item)
                            }
                        }
                    },
                )
            }
        }
    }

    if (confirmClear) {
        val scopedName = state.selectedSetId?.let { id ->
            state.availableSets.firstOrNull { it.first == id }?.second
        }
        ConfirmDialog(
            title = if (scopedName != null) "Clear difficult words for $scopedName?" else "Clear all difficult words?",
            body = "Words will be removed from the Difficult Words list. Missed words will still be added back automatically if you miss them again.",
            confirmLabel = "Clear",
            destructive = true,
            onConfirm = {
                confirmClear = false
                vm.clearList(state.selectedSetId)
            },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
private fun DifficultWordRow(
    item: DifficultCardItem,
    showSetTitle: Boolean,
    onMarkMastered: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.stat.failCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                text = "Missed ${item.stat.failCount}\u00d7",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "Flagged",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    if (item.stat.consecutiveCorrect > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "${item.stat.consecutiveCorrect}/${DifficultWordsPolicy.GRADUATION_STREAK} streak",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    if (showSetTitle) {
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = item.setTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(onClick = onMarkMastered) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircleOutline,
                        contentDescription = "Mark mastered and remove from difficult words",
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            VocabRow(
                languageA = item.card.languageA,
                languageB = item.card.languageB,
                notes = item.card.notes,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}
