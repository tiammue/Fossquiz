package com.fossquiz.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LibraryAddCheck
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.fossquiz.app.data.LibrarySet
import com.fossquiz.app.data.StreakInfo
import com.fossquiz.app.data.StreakManager
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.server.WebServerManager
import com.fossquiz.app.spanish.SpanishVocabRepository
import com.fossquiz.app.sync.SyncManager
import com.fossquiz.app.sync.SyncSettingsManager
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import com.fossquiz.app.ui.formatUpdated
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class HomeState(
    val loaded: Boolean = false,
    val sets: List<LibrarySet> = emptyList(),
    val streak: StreakInfo = StreakInfo(0, 0, false, 0, 0),
    val difficultTotal: Int = 0,
    val difficultCountBySet: Map<String, Int> = emptyMap(),
    val spanishDueCount: Int = 0,
    val spanishNewCount: Int = 0,
    val spanishScopeLabel: String = "Starter Deck",
)

class HomeViewModel(
    private val repository: StudyRepository,
    private val spanishRepository: SpanishVocabRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { repository.seedSampleIfEmpty() }.onFailure { /* ignore */ }
            runCatching { spanishRepository.ensureSeeded() }.onFailure { /* ignore */ }
            combine(
                repository.observeLibrary(),
                repository.observeHistory(),
                repository.observeDifficultCards(null),
                spanishRepository.observeScopedSnapshot(),
            ) { sets, history, difficultCards, spanishSnapshot ->
                val streak = StreakManager.calculate(history)
                val difficultBySet = difficultCards.groupingBy { it.card.setId }.eachCount()
                HomeState(
                    loaded = true,
                    sets = sets,
                    streak = streak,
                    difficultTotal = difficultCards.size,
                    difficultCountBySet = difficultBySet,
                    spanishDueCount = spanishSnapshot.dailyPlan.dueCards.size,
                    spanishNewCount = spanishSnapshot.dailyPlan.newCards.size,
                    spanishScopeLabel = spanishSnapshot.resolvedScope.summaryLabel,
                )
            }.collect { newState ->
                _state.value = newState
            }
        }
    }
}

private enum class LibrarySort(val label: String) {
    RECENT("Recent"),
    TITLE("A\u2013Z"),
    CARDS("Most cards"),
    DIFFICULT("Most difficult"),
}

private val Accents = listOf(
    Color(0xFFC24E26),
    Color(0xFF1F6B4A),
    Color(0xFF3E5875),
    Color(0xFF8A5A2A),
)

@Composable
fun HomeRoute(
    repository: StudyRepository,
    spanishRepository: SpanishVocabRepository,
    syncSettingsManager: SyncSettingsManager,
    syncManager: SyncManager,
    nav: NavHostController,
    onOpenSet: (String) -> Unit,
    onOpenSpanishSrs: () -> Unit,
    onCreate: () -> Unit,
    onImport: () -> Unit,
    onWebServer: () -> Unit,
    onSettings: () -> Unit,
    onHistory: (String?) -> Unit,
    onDifficultWords: () -> Unit,
    onBasics: () -> Unit,
    onStudyMulti: (mode: String, setIds: List<String>) -> Unit,
) {
    val vm = viewModel { HomeViewModel(repository, spanishRepository) }
    val state by vm.state.collectAsState()
    val serverState by WebServerManager.state.collectAsState()
    val syncConfig by syncSettingsManager.config.collectAsState()
    val syncUiState by syncManager.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var query by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf(LibrarySort.RECENT) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Prune any deleted set IDs from active selection
    val validSetIds = remember(state.sets) { state.sets.map { it.set.id }.toSet() }
    LaunchedEffect(validSetIds) {
        val cleaned = selectedIds.intersect(validSetIds)
        if (cleaned != selectedIds) selectedIds = cleaned
        if (state.sets.isEmpty() && selectionMode) selectionMode = false
    }

    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selectedIds = emptySet()
    }

    val homeEntry = nav.currentBackStackEntry
    LaunchedEffect(homeEntry) {
        val handle = homeEntry?.savedStateHandle ?: return@LaunchedEffect
        handle.getStateFlow("importedCount", 0).collect { count ->
            if (count > 0) {
                val label = if (count == 1) "1 set" else "$count sets"
                snackbar.showSnackbar("Imported $label")
                handle["importedCount"] = 0
            }
        }
    }

    val needle = query.trim()
    val filtered = state.sets.filter { library ->
        needle.isEmpty() ||
            library.set.title.contains(needle, ignoreCase = true) ||
            library.set.description.contains(needle, ignoreCase = true) ||
            library.cards.any {
                it.languageA.contains(needle, ignoreCase = true) ||
                    it.languageB.contains(needle, ignoreCase = true) ||
                    it.notes.contains(needle, ignoreCase = true)
            }
    }.let { list ->
        when (sortBy) {
            LibrarySort.RECENT -> list.sortedByDescending { it.set.updatedAt }
            LibrarySort.TITLE -> list.sortedBy { it.set.title.lowercase() }
            LibrarySort.CARDS -> list.sortedByDescending { it.cards.size }
            LibrarySort.DIFFICULT -> list.sortedByDescending { state.difficultCountBySet[it.set.id] ?: 0 }
        }
    }

    val totalCardsInLibrary = remember(state.sets) { state.sets.sumOf { it.cards.size } }

    val selectedSets = state.sets.filter { it.set.id in selectedIds }
    val selectedPlayableCards = selectedSets.sumOf { lib ->
        lib.cards.count { it.languageA.isNotBlank() && it.languageB.isNotBlank() }
    }

    fun toggleSelected(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButton(onClick = onCreate) {
                    Icon(Icons.Filled.Add, contentDescription = "New set")
                }
            }
        },
        bottomBar = {
            if (selectionMode) {
                MultiUnitStudyBar(
                    selectedUnitCount = selectedSets.size,
                    selectedCardCount = selectedPlayableCards,
                    onStudy = { mode ->
                        val orderedIds = selectedSets.map { it.set.id }
                        if (orderedIds.isNotEmpty()) {
                            onStudyMulti(mode, orderedIds)
                        }
                    },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding() + 18.dp,
                bottom = padding.calculateBottomPadding() + if (selectionMode) 24.dp else 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                if (selectionMode) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                IconButton(
                                    onClick = {
                                        selectionMode = false
                                        selectedIds = emptySet()
                                    },
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Exit multi-unit selection")
                                }
                                Column {
                                    Text(
                                        text = if (selectedSets.isEmpty()) {
                                            "Select units to study"
                                        } else {
                                            "${selectedSets.size} ${if (selectedSets.size == 1) "unit" else "units"} selected"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = "$selectedPlayableCards playable ${if (selectedPlayableCards == 1) "card" else "cards"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    val filteredIds = filtered.map { it.set.id }.toSet()
                                    selectedIds = if (filteredIds.isNotEmpty() && filteredIds.all { it in selectedIds }) {
                                        selectedIds - filteredIds
                                    } else {
                                        selectedIds + filteredIds
                                    }
                                },
                            ) {
                                val allVisibleSelected = filtered.isNotEmpty() && filtered.all { it.set.id in selectedIds }
                                Text(if (allVisibleSelected) "Clear" else "Select all")
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Fossquiz", style = MaterialTheme.typography.headlineLarge)
                            Text(
                                text = if (state.loaded && state.sets.isNotEmpty()) {
                                    "${state.sets.size} ${if (state.sets.size == 1) "unit" else "units"} \u00b7 $totalCardsInLibrary ${if (totalCardsInLibrary == 1) "card" else "cards"} on this device"
                                } else {
                                    "Study sets that stay on this device."
                                },
                                modifier = Modifier.padding(top = 2.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Interactive Streak Badge using theme-aware colors
                        val streakAccent = when {
                            state.streak.studiedToday -> MaterialTheme.colorScheme.secondary
                            state.streak.currentStreak > 0 -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val streakContainer = when {
                            state.streak.studiedToday -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            state.streak.currentStreak > 0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = streakContainer,
                                border = BorderStroke(1.dp, streakAccent.copy(alpha = 0.35f)),
                                modifier = Modifier.clickable { onHistory(null) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        if (state.streak.studiedToday) "\uD83D\uDD25" else if (state.streak.currentStreak > 0) "\u23F3" else "\u2728",
                                        fontSize = 18.sp,
                                    )
                                    Column {
                                        Text(
                                            "${state.streak.currentStreak} day${if (state.streak.currentStreak == 1) "" else "s"}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = streakAccent,
                                        )
                                        Text(
                                            if (state.streak.studiedToday) "Studied today" else if (state.streak.currentStreak > 0) "Study today!" else "Start streak",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            if (syncConfig.isConfigured) {
                                Surface(
                                    onClick = {
                                        if (!syncUiState.isSyncing) {
                                            coroutineScope.launch {
                                                val res = syncManager.syncNow(forceFull = false)
                                                snackbar.currentSnackbarData?.dismiss()
                                                snackbar.showSnackbar(
                                                    res.fold(
                                                        onSuccess = { it },
                                                        onFailure = { "Sync failed: ${it.message}" },
                                                    ),
                                                )
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            syncUiState.lastError != null -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                            syncUiState.lastSuccessAt > 0L -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                        },
                                    ),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(11.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (syncUiState.isSyncing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Sync,
                                                contentDescription = "Sync with server",
                                                tint = when {
                                                    syncUiState.lastError != null -> MaterialTheme.colorScheme.error
                                                    syncUiState.lastSuccessAt > 0L -> MaterialTheme.colorScheme.secondary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            Surface(
                                onClick = onSettings,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                            ) {
                                Box(
                                    modifier = Modifier.padding(11.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = "Settings",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (serverState.isRunning) {
                    val url = serverState.urls.firstOrNull() ?: "http://localhost:${serverState.port}"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        onClick = onWebServer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(10.dp),
                                ) {}
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "Web server is active",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            TextButton(onClick = { WebServerManager.stop(context) }) {
                                Text("Stop")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search sets and vocabulary") },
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

                // Scrollable Quick Actions row so items never clip on narrow displays
                LazyRow(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        QuickActionChip(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            label = "Basics",
                            highlighted = true,
                            onClick = onBasics,
                        )
                    }
                    item {
                        val ready = state.spanishDueCount + state.spanishNewCount
                        QuickActionChip(
                            icon = Icons.Filled.Translate,
                            label = if (ready > 0) "Spanish SRS ($ready)" else "Spanish SRS",
                            highlighted = true,
                            onClick = onOpenSpanishSrs,
                        )
                    }
                    if (state.sets.size >= 2 && !selectionMode) {
                        item {
                            QuickActionChip(
                                icon = Icons.Filled.LibraryAddCheck,
                                label = "Multi-unit",
                                highlighted = true,
                                onClick = {
                                    selectionMode = true
                                    selectedIds = emptySet()
                                },
                            )
                        }
                    }
                    item {
                        QuickActionChip(
                            icon = Icons.Filled.LocalFireDepartment,
                            label = if (state.difficultTotal > 0) "Difficult (${state.difficultTotal})" else "Difficult",
                            onClick = onDifficultWords,
                        )
                    }
                    item {
                        QuickActionChip(
                            icon = Icons.Filled.FileUpload,
                            label = "Import",
                            onClick = onImport,
                        )
                    }
                    item {
                        QuickActionChip(
                            icon = Icons.AutoMirrored.Filled.ShowChart,
                            label = "Stats",
                            onClick = { onHistory(null) },
                        )
                    }
                }
            }

            // Featured Spanish SRS (DE → ES) Deck Banner
            if (!selectionMode && needle.isEmpty()) {
                item {
                    val readyCount = state.spanishDueCount + state.spanishNewCount
                    Surface(
                        onClick = onOpenSpanishSrs,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Translate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Spanish SRS (DE \u2192 ES)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = if (readyCount > 0) {
                                            "${state.spanishScopeLabel} \u00b7 ${state.spanishDueCount} due \u00b7 ${state.spanishNewCount} new"
                                        } else {
                                            "${state.spanishScopeLabel} \u00b7 All caught up \u00b7 Tap to adjust units"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open Spanish SRS",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            // Basics & Grammar Menu Banner
            if (!selectionMode && needle.isEmpty()) {
                item {
                    Surface(
                        onClick = onBasics,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Basics & Grammar",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    Text(
                                        text = "Colors, numbers, pronouns, tempus & word endings",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open Basics and Grammar",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }

            // Prominent Difficult Words Practice Banner when user has frequently missed words
            if (!selectionMode && state.difficultTotal > 0 && needle.isEmpty()) {
                item {
                    Surface(
                        onClick = onDifficultWords,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Difficult Words (${state.difficultTotal})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        text = "Practice words you miss often",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open Difficult Words",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            when {
                !state.loaded -> item { LoadingBox() }
                state.sets.isEmpty() -> item {
                    EmptyMessage(
                        title = "No sets yet",
                        body = "Create a set, import vocabulary from a JSON file, or start the web server to upload from a computer.",
                        actionLabel = "Import vocabulary",
                        onAction = onImport,
                    )
                }
                filtered.isEmpty() -> item {
                    EmptyMessage(
                        title = "Nothing matches",
                        body = "Try a different word, or clear the search.",
                        actionLabel = "Clear search",
                        onAction = { query = "" },
                    )
                }
                else -> {
                    if (!selectionMode && state.sets.size >= 2 && needle.isEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Long-press a unit to combine multiple.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Box {
                                    TextButton(
                                        onClick = { sortMenuOpen = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Sort,
                                            contentDescription = "Sort units",
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(sortBy.label, style = MaterialTheme.typography.labelMedium)
                                    }
                                    DropdownMenu(
                                        expanded = sortMenuOpen,
                                        onDismissRequest = { sortMenuOpen = false },
                                    ) {
                                        LibrarySort.entries.forEach { option ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        option.label,
                                                        fontWeight = if (option == sortBy) FontWeight.Bold else FontWeight.Normal,
                                                    )
                                                },
                                                onClick = {
                                                    sortBy = option
                                                    sortMenuOpen = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    items(filtered, key = { it.set.id }) { library ->
                        val isSelected = library.set.id in selectedIds
                        SetCard(
                            library = library,
                            difficultCount = state.difficultCountBySet[library.set.id] ?: 0,
                            selectionMode = selectionMode,
                            selected = isSelected,
                            onClick = {
                                if (selectionMode) {
                                    toggleSelected(library.set.id)
                                } else {
                                    onOpenSet(library.set.id)
                                }
                            },
                            onLongClick = {
                                if (!selectionMode) {
                                    selectionMode = true
                                    selectedIds = setOf(library.set.id)
                                } else {
                                    toggleSelected(library.set.id)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (highlighted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MultiUnitStudyBar(
    selectedUnitCount: Int,
    selectedCardCount: Int,
    onStudy: (mode: String) -> Unit,
) {
    val canStudy = selectedUnitCount > 0 && selectedCardCount > 0
    val canMatch = selectedUnitCount > 0 && selectedCardCount >= 2

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (selectedUnitCount == 0) {
                    "Tap units above to combine them"
                } else {
                    "Study $selectedUnitCount ${if (selectedUnitCount == 1) "unit" else "units"} ($selectedCardCount cards)"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { onStudy("flash") },
                    enabled = canStudy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.height(2.dp))
                        Text("Cards", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                FilledTonalButton(
                    onClick = { onStudy("learn") },
                    enabled = canStudy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.height(2.dp))
                        Text("Learn", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { onStudy("match") },
                    enabled = canMatch,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.height(2.dp))
                        Text("Match", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { onStudy("test") },
                    enabled = canStudy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.height(2.dp))
                        Text("Test", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetCard(
    library: LibrarySet,
    difficultCount: Int,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val set = library.set
    val count = library.cards.size
    val accent = Accents[Math.floorMod(set.id.hashCode(), Accents.size)]
    val labelA = set.languageAName.ifBlank { "Language A" }
    val labelB = set.languageBName.ifBlank { "Language B" }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(if (selected) MaterialTheme.colorScheme.primary else accent),
            )
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                        contentDescription = if (selected) "Selected" else "Not selected",
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = set.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Serif,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (difficultCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                        ) {
                            Text(
                                text = "$difficultCount hard",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (set.description.isNotBlank()) {
                    Text(
                        text = set.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (count == 1) "1 card \u00b7 $labelA \u2194 $labelB" else "$count cards \u00b7 $labelA \u2194 $labelB",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatUpdated(set.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
