package com.fossquiz.app.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.StudySetEntity
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.ConfirmDialog
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class DraftCard(
    val id: String = UUID.randomUUID().toString(),
    val languageA: String = "",
    val languageB: String = "",
    val notes: String = "",
    val starred: Boolean = false,
)

data class EditState(
    val loading: Boolean = false,
    val missing: Boolean = false,
    val title: String = "",
    val description: String = "",
    val languageAName: String = "Language A",
    val languageBName: String = "Language B",
    val cards: List<DraftCard> = listOf(DraftCard(), DraftCard()),
    val createdAt: Long = System.currentTimeMillis(),
    val bestMatchMillis: Long = 0,
    val error: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val dirty: Boolean = false,
)

class EditViewModel(
    private val repository: StudyRepository,
    private val existingId: String?,
) : ViewModel() {
    val targetId: String = existingId ?: UUID.randomUUID().toString()
    private val _state = MutableStateFlow(EditState(loading = existingId != null))
    val state: StateFlow<EditState> = _state.asStateFlow()

    init {
        if (existingId != null) {
            viewModelScope.launch {
                val set = repository.getSet(existingId)
                if (set == null) {
                    _state.update { it.copy(loading = false, missing = true) }
                    return@launch
                }
                val cards = repository.getCards(existingId).map {
                    DraftCard(it.id, it.languageA, it.languageB, it.notes, it.starred)
                }
                _state.update {
                    it.copy(
                        loading = false,
                        missing = false,
                        title = set.title,
                        description = set.description,
                        languageAName = set.languageAName.ifBlank { "Language A" },
                        languageBName = set.languageBName.ifBlank { "Language B" },
                        cards = cards.ifEmpty { listOf(DraftCard()) },
                        createdAt = set.createdAt,
                        bestMatchMillis = set.bestMatchMillis,
                        dirty = false,
                    )
                }
            }
        }
    }

    fun updateTitle(value: String) = edit { it.copy(title = value) }
    fun updateDescription(value: String) = edit { it.copy(description = value) }
    fun updateLanguageAName(value: String) = edit { it.copy(languageAName = value) }
    fun updateLanguageBName(value: String) = edit { it.copy(languageBName = value) }

    fun swapAllSides() = edit { state ->
        state.copy(
            languageAName = state.languageBName,
            languageBName = state.languageAName,
            cards = state.cards.map { card ->
                card.copy(
                    languageA = card.languageB,
                    languageB = card.languageA,
                )
            },
        )
    }

    fun updateCard(
        id: String,
        languageA: String? = null,
        languageB: String? = null,
        notes: String? = null,
        starred: Boolean? = null,
    ) {
        edit { state ->
            state.copy(
                cards = state.cards.map { card ->
                    if (card.id != id) card
                    else card.copy(
                        languageA = languageA ?: card.languageA,
                        languageB = languageB ?: card.languageB,
                        notes = notes ?: card.notes,
                        starred = starred ?: card.starred,
                    )
                },
            )
        }
    }

    fun addCard() = edit { it.copy(cards = it.cards + DraftCard()) }

    fun removeCard(id: String) = edit { state ->
        state.copy(cards = state.cards.filterNot { it.id == id }.ifEmpty { listOf(DraftCard()) })
    }

    fun moveCard(index: Int, delta: Int) = edit { state ->
        val target = index + delta
        if (target !in state.cards.indices) return@edit state
        val next = state.cards.toMutableList()
        val card = next.removeAt(index)
        next.add(target, card)
        state.copy(cards = next)
    }

    fun save() {
        val snapshot = _state.value
        if (snapshot.saving || snapshot.missing || snapshot.saved) return
        val title = snapshot.title.trim()
        if (title.isEmpty()) {
            _state.update { it.copy(error = "Give this set a title.") }
            return
        }
        val partial = snapshot.cards.any { card ->
            card.languageA.isBlank() xor card.languageB.isBlank()
        }
        if (partial) {
            _state.update { it.copy(error = "Fill in both languages, or clear the unfinished card.") }
            return
        }
        val complete = snapshot.cards.filter { it.languageA.isNotBlank() && it.languageB.isNotBlank() }
        if (complete.isEmpty()) {
            _state.update { it.copy(error = "Add at least one vocabulary card.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = null) }
            try {
                val now = System.currentTimeMillis()
                repository.save(
                    StudySetEntity(
                        id = targetId,
                        title = title,
                        description = snapshot.description.trim(),
                        languageAName = snapshot.languageAName.trim().ifBlank { "Language A" },
                        languageBName = snapshot.languageBName.trim().ifBlank { "Language B" },
                        createdAt = snapshot.createdAt,
                        updatedAt = now,
                        bestMatchMillis = snapshot.bestMatchMillis,
                    ),
                    complete.mapIndexed { index, card ->
                        CardEntity(
                            id = card.id,
                            setId = targetId,
                            languageA = card.languageA.trim(),
                            languageB = card.languageB.trim(),
                            notes = card.notes.trim(),
                            position = index,
                            starred = card.starred,
                        )
                    },
                )
                _state.update { it.copy(saving = false, saved = true, dirty = false) }
            } catch (_: Exception) {
                _state.update {
                    it.copy(saving = false, error = "Couldn't save. Try again.")
                }
            }
        }
    }

    private fun edit(block: (EditState) -> EditState) {
        _state.update { current ->
            if (current.missing) current
            else block(current).copy(dirty = true, error = null, saved = false)
        }
    }
}

@Composable
fun EditRoute(
    repository: StudyRepository,
    setId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val vm = viewModel(key = "edit-${setId ?: "new"}") { EditViewModel(repository, setId) }
    val state by vm.state.collectAsState()
    var discard by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    var previousCount by remember { mutableIntStateOf(-1) }

    LaunchedEffect(state.saved) {
        if (state.saved) onSaved(vm.targetId)
    }

    LaunchedEffect(state.error) {
        val msg = state.error ?: return@LaunchedEffect
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(msg)
    }

    LaunchedEffect(state.loading, state.cards.size) {
        if (state.loading) return@LaunchedEffect
        if (previousCount >= 0 && state.cards.size > previousCount) {
            listState.animateScrollToItem(state.cards.lastIndex.coerceAtLeast(0) + 1)
        }
        previousCount = state.cards.size
    }

    BackHandler(enabled = state.dirty && !state.saved && !state.missing) { discard = true }

    AppScaffold(
        title = if (setId == null) "New set" else "Edit vocabulary",
        onBack = {
            if (state.dirty && !state.missing) discard = true else onBack()
        },
        snackbarHostState = snackbar,
        actions = {
            if (!state.missing) {
                TextButton(onClick = vm::save, enabled = !state.saving && !state.loading) {
                    Text(if (state.saving) "Saving" else "Save")
                }
            }
        },
    ) { padding ->
        when {
            state.loading -> LoadingBox(Modifier.padding(padding))
            state.missing -> EmptyMessage(
                title = "This set is gone",
                body = "It may have been deleted.",
                modifier = Modifier.padding(padding),
                actionLabel = "Back",
                onAction = onBack,
            )
            else -> LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text(
                        "Set details",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Serif,
                    )
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = vm::updateTitle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        label = { Text("Title") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next,
                        ),
                    )
                    OutlinedTextField(
                        value = state.description,
                        onValueChange = vm::updateDescription,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        label = { Text("Description") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = state.languageAName,
                            onValueChange = vm::updateLanguageAName,
                            modifier = Modifier.weight(1f),
                            label = { Text("Language A name") },
                            singleLine = true,
                            placeholder = { Text("Spanish") },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next,
                            ),
                        )
                        OutlinedTextField(
                            value = state.languageBName,
                            onValueChange = vm::updateLanguageBName,
                            modifier = Modifier.weight(1f),
                            label = { Text("Language B name") },
                            singleLine = true,
                            placeholder = { Text("English") },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next,
                            ),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = vm::swapAllSides) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                            Text("Swap A \u2194 B on all cards", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    state.error?.let { message ->
                        Text(
                            message,
                            modifier = Modifier.padding(top = 8.dp),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 12.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    )
                    Text(
                        "Vocabulary (${state.cards.size})",
                        modifier = Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Serif,
                    )
                    Text(
                        "Each card has ${state.languageAName.ifBlank { "Language A" }}, " +
                            "${state.languageBName.ifBlank { "Language B" }}, and optional notes.",
                        modifier = Modifier.padding(top = 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                itemsIndexed(state.cards, key = { _, card -> card.id }) { index, card ->
                    DraftCardEditor(
                        index = index,
                        count = state.cards.size,
                        card = card,
                        languageAName = state.languageAName.ifBlank { "Language A" },
                        languageBName = state.languageBName.ifBlank { "Language B" },
                        onLanguageA = { vm.updateCard(card.id, languageA = it) },
                        onLanguageB = { vm.updateCard(card.id, languageB = it) },
                        onNotes = { vm.updateCard(card.id, notes = it) },
                        onStar = { vm.updateCard(card.id, starred = !card.starred) },
                        onRemove = { vm.removeCard(card.id) },
                        onMoveUp = { vm.moveCard(index, -1) },
                        onMoveDown = { vm.moveCard(index, 1) },
                    )
                }
                item {
                    Button(onClick = vm::addCard, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("Add card", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }

    if (discard) {
        ConfirmDialog(
            title = "Discard changes?",
            body = "Edits that aren't saved will be dropped.",
            confirmLabel = "Discard",
            onConfirm = {
                discard = false
                onBack()
            },
            onDismiss = { discard = false },
        )
    }
}

@Composable
private fun DraftCardEditor(
    index: Int,
    count: Int,
    card: DraftCard,
    languageAName: String,
    languageBName: String,
    onLanguageA: (String) -> Unit,
    onLanguageB: (String) -> Unit,
    onNotes: (String) -> Unit,
    onStar: () -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Card ${index + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onStar) {
                    Icon(
                        imageVector = if (card.starred) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (card.starred) "Unstar" else "Star",
                        tint = if (card.starred) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(onClick = onMoveUp, enabled = index > 0) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up")
                }
                IconButton(onClick = onMoveDown, enabled = index < count - 1) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down")
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove card")
                }
            }
            OutlinedTextField(
                value = card.languageA,
                onValueChange = onLanguageA,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(languageAName) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
            )
            OutlinedTextField(
                value = card.languageB,
                onValueChange = onLanguageB,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(languageBName) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
            )
            OutlinedTextField(
                value = card.notes,
                onValueChange = onNotes,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Notes") },
                placeholder = { Text("Hint, example, gender…") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }
}
