package com.fossquiz.app.ui.set

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.StudyRepository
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
    val loaded: Boolean,
)

class SetViewModel(
    private val repository: StudyRepository,
    private val setId: String,
) : ViewModel() {
    val details: StateFlow<SetDetails> = combine(
        repository.observeSet(setId),
        repository.observeCards(setId),
    ) { set, cards ->
        SetDetails(set = set, cards = cards, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetDetails(null, emptyList(), false))

    fun toggleStar(card: CardEntity) {
        viewModelScope.launch {
            repository.updateCard(card.copy(starred = !card.starred))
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
            playable = playable,
            onEdit = onEdit,
            onHistory = onHistory,
            onFlashcards = onFlashcards,
            onLearn = onLearn,
            onMatch = onMatch,
            onTest = onTest,
            onToggleStar = vm::toggleStar,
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
    playable: Int,
    onEdit: () -> Unit,
    onHistory: () -> Unit,
    onFlashcards: () -> Unit,
    onLearn: () -> Unit,
    onMatch: () -> Unit,
    onTest: () -> Unit,
    onToggleStar: (CardEntity) -> Unit,
) {
    val starred = cards.count { it.starred }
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
                if (starred > 0) append(" \u00b7 $starred starred")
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
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Text("Edit vocabulary", modifier = Modifier.padding(start = 8.dp))
                }
                OutlinedButton(onClick = onHistory, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null)
                    Text("History & Stats", modifier = Modifier.padding(start = 8.dp))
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
                "$labelA \u00b7 $labelB \u00b7 Notes",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (cards.isEmpty()) {
            item {
                Text(
                    "No cards yet. Tap Edit above to add some.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        } else {
            items(cards, key = { it.id }) { card ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VocabRow(
                            languageA = card.languageA,
                            languageB = card.languageB,
                            notes = card.notes,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onToggleStar(card) }) {
                            Icon(
                                imageVector = if (card.starred) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = if (card.starred) "Unstar card" else "Star card",
                                tint = if (card.starred) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun jsonFor(set: StudySetEntity, cards: List<CardEntity>): String {
    return VocabJson.export(
        title = set.title,
        description = set.description,
        languageAName = set.languageAName,
        languageBName = set.languageBName,
        cards = cards.map { VocabCard(it.languageA, it.languageB, it.notes) },
    )
}

private fun copyJson(context: Context, set: StudySetEntity, cards: List<CardEntity>) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val json = jsonFor(set, cards)
    clipboard.setPrimaryClip(ClipData.newPlainText("Fossquiz set", json))
}

private fun shareJson(context: Context, set: StudySetEntity, cards: List<CardEntity>): Boolean {
    val json = jsonFor(set, cards)
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TITLE, set.title)
        putExtra(Intent.EXTRA_TEXT, json)
        type = "text/plain"
    }
    return try {
        context.startActivity(Intent.createChooser(sendIntent, "Share \u201c${set.title}\u201d"))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
