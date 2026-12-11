package com.fossquiz.app.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.ai.AiClient
import com.fossquiz.app.ai.AiConfig
import com.fossquiz.app.ai.AiSettingsManager
import com.fossquiz.app.ai.AiVocabAction
import com.fossquiz.app.ai.AiVocabCardInput
import com.fossquiz.app.ai.LautschriftTarget
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.StudySetEntity
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.ConfirmDialog
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import kotlinx.coroutines.Job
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

data class AiCardDiff(
    val cardNumber: Int,
    val before: DraftCard,
    val after: DraftCard,
) {
    val changedA: Boolean get() = before.languageA != after.languageA
    val changedB: Boolean get() = before.languageB != after.languageB
    val changedNotes: Boolean get() = before.notes != after.notes
}

data class AiEditPreview(
    val action: AiVocabAction,
    val providerLabel: String,
    val updatedLanguageAName: String?,
    val updatedLanguageBName: String?,
    val updatedCards: List<DraftCard>,
    val diffs: List<AiCardDiff>,
)

private data class AiUndoSnapshot(
    val languageAName: String,
    val languageBName: String,
    val cards: List<DraftCard>,
    val dirty: Boolean,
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
    val aiRunning: Boolean = false,
    val aiProgress: String? = null,
    val aiPreview: AiEditPreview? = null,
    val aiNotice: String? = null,
    val canUndoAi: Boolean = false,
)

class EditViewModel(
    private val repository: StudyRepository,
    private val aiSettingsManager: AiSettingsManager,
    private val aiClient: AiClient,
    private val existingId: String?,
) : ViewModel() {
    val targetId: String = existingId ?: UUID.randomUUID().toString()
    private val _state = MutableStateFlow(EditState(loading = existingId != null))
    val state: StateFlow<EditState> = _state.asStateFlow()

    private var aiJob: Job? = null
    private var lastAiUndoSnapshot: AiUndoSnapshot? = null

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

    fun runAi(action: AiVocabAction, lautschriftTarget: LautschriftTarget) {
        val snapshot = _state.value
        if (snapshot.aiRunning || snapshot.loading || snapshot.missing) return
        val config = aiSettingsManager.currentConfig()
        if (!config.isConfigured) {
            _state.update { it.copy(error = "Configure an AI API key in Settings first.") }
            return
        }
        val nonEmptyCount = snapshot.cards.count { it.languageA.isNotBlank() || it.languageB.isNotBlank() }
        if (nonEmptyCount == 0) {
            _state.update { it.copy(error = "Add at least one vocabulary card before using AI.") }
            return
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val actionVerb = when (action) {
                AiVocabAction.FIX_ALL -> "Checking"
                AiVocabAction.ADD_LAUTSCHRIFT -> "Adding Lautschrift to"
                AiVocabAction.FIX_AND_LAUTSCHRIFT -> "Checking & adding Lautschrift to"
            }
            _state.update {
                it.copy(
                    aiRunning = true,
                    aiProgress = "$actionVerb $nonEmptyCount ${if (nonEmptyCount == 1) "card" else "cards"} with ${config.model}…",
                    aiPreview = null,
                    error = null,
                )
            }

            val inputs = snapshot.cards.map { card ->
                AiVocabCardInput(
                    id = card.id,
                    languageA = card.languageA,
                    languageB = card.languageB,
                    notes = card.notes,
                )
            }
            val result = aiClient.processVocabulary(
                config = config,
                action = action,
                lautschriftTarget = lautschriftTarget,
                title = snapshot.title.ifBlank { "Untitled set" },
                languageAName = snapshot.languageAName.ifBlank { "Language A" },
                languageBName = snapshot.languageBName.ifBlank { "Language B" },
                cards = inputs,
                onProgress = { completed, total ->
                    if (total > 1) {
                        val currentBatch = (completed + 1).coerceAtMost(total)
                        _state.update {
                            it.copy(
                                aiProgress = "$actionVerb batch $currentBatch of $total with ${config.model}…",
                            )
                        }
                    }
                },
            )

            result.fold(
                onSuccess = { aiResult ->
                    val current = _state.value
                    val returnedById = aiResult.cards.associateBy { it.id }
                    val updatedCards = current.cards.map { existing ->
                        val updated = returnedById[existing.id]
                        if (updated == null) existing
                        else existing.copy(
                            languageA = updated.languageA,
                            languageB = updated.languageB,
                            notes = updated.notes,
                        )
                    }
                    val diffs = current.cards.zip(updatedCards).mapIndexedNotNull { idx, (before, after) ->
                        if (before.languageA != after.languageA ||
                            before.languageB != after.languageB ||
                            before.notes != after.notes
                        ) {
                            AiCardDiff(cardNumber = idx + 1, before = before, after = after)
                        } else {
                            null
                        }
                    }
                    val newLangA = aiResult.languageAName
                        ?.takeIf { isGenericLanguageName(current.languageAName) && !it.equals(current.languageAName, ignoreCase = true) }
                    val newLangB = aiResult.languageBName
                        ?.takeIf { isGenericLanguageName(current.languageBName) && !it.equals(current.languageBName, ignoreCase = true) }

                    if (diffs.isEmpty() && newLangA == null && newLangB == null) {
                        _state.update {
                            it.copy(
                                aiRunning = false,
                                aiProgress = null,
                                aiNotice = "Everything already looks good \u2014 no changes needed.",
                                canUndoAi = false,
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                aiRunning = false,
                                aiProgress = null,
                                aiPreview = AiEditPreview(
                                    action = action,
                                    providerLabel = "${config.providerDisplayName} \u00b7 ${config.model}",
                                    updatedLanguageAName = newLangA,
                                    updatedLanguageBName = newLangB,
                                    updatedCards = updatedCards,
                                    diffs = diffs,
                                ),
                            )
                        }
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            aiRunning = false,
                            aiProgress = null,
                            error = error.message ?: "AI request failed.",
                        )
                    }
                },
            )
        }
    }

    fun cancelAi() {
        aiJob?.cancel()
        aiJob = null
        _state.update { it.copy(aiRunning = false, aiProgress = null) }
    }

    fun dismissAiPreview() {
        _state.update { it.copy(aiPreview = null) }
    }

    fun applyAiPreview() {
        val current = _state.value
        val preview = current.aiPreview ?: return
        lastAiUndoSnapshot = AiUndoSnapshot(
            languageAName = current.languageAName,
            languageBName = current.languageBName,
            cards = current.cards,
            dirty = current.dirty,
        )
        val count = preview.diffs.size
        val summary = when {
            count > 0 -> "Updated $count ${if (count == 1) "card" else "cards"} with AI"
            else -> "Updated language names with AI"
        }
        _state.update {
            it.copy(
                languageAName = preview.updatedLanguageAName ?: it.languageAName,
                languageBName = preview.updatedLanguageBName ?: it.languageBName,
                cards = preview.updatedCards,
                dirty = true,
                saved = false,
                error = null,
                aiPreview = null,
                aiNotice = summary,
                canUndoAi = true,
            )
        }
    }

    fun undoAiChanges() {
        val snapshot = lastAiUndoSnapshot ?: return
        lastAiUndoSnapshot = null
        _state.update {
            it.copy(
                languageAName = snapshot.languageAName,
                languageBName = snapshot.languageBName,
                cards = snapshot.cards,
                dirty = snapshot.dirty,
                canUndoAi = false,
                aiNotice = null,
            )
        }
    }

    fun consumeAiNotice() {
        _state.update { it.copy(aiNotice = null) }
    }

    fun save() {
        val snapshot = _state.value
        if (snapshot.saving || snapshot.missing || snapshot.saved || snapshot.aiRunning) return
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

    private fun isGenericLanguageName(name: String): Boolean {
        val normalized = name.trim().lowercase()
        return normalized.isEmpty() ||
            normalized == "language a" ||
            normalized == "language b" ||
            normalized == "side a" ||
            normalized == "side b"
    }
}

@Composable
fun EditRoute(
    repository: StudyRepository,
    aiSettingsManager: AiSettingsManager,
    aiClient: AiClient,
    setId: String?,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val vm = viewModel(key = "edit-${setId ?: "new"}") {
        EditViewModel(repository, aiSettingsManager, aiClient, setId)
    }
    val state by vm.state.collectAsState()
    val aiConfig by aiSettingsManager.config.collectAsState()
    var discard by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var lautschriftTarget by remember { mutableStateOf(LautschriftTarget.LANGUAGE_A) }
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

    LaunchedEffect(state.aiNotice) {
        val msg = state.aiNotice ?: return@LaunchedEffect
        val allowUndo = state.canUndoAi
        vm.consumeAiNotice()
        snackbar.currentSnackbarData?.dismiss()
        val res = snackbar.showSnackbar(
            message = msg,
            actionLabel = if (allowUndo) "Undo" else null,
            duration = if (allowUndo) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (res == SnackbarResult.ActionPerformed && allowUndo) {
            vm.undoAiChanges()
        }
    }

    LaunchedEffect(state.loading, state.cards.size) {
        if (state.loading) return@LaunchedEffect
        if (previousCount >= 0 && state.cards.size > previousCount) {
            listState.animateScrollToItem(state.cards.lastIndex.coerceAtLeast(0) + 1)
        }
        previousCount = state.cards.size
    }

    BackHandler(enabled = state.dirty && !state.saved && !state.missing && !state.aiRunning) {
        discard = true
    }

    val labelA = state.languageAName.ifBlank { "Language A" }
    val labelB = state.languageBName.ifBlank { "Language B" }

    AppScaffold(
        title = if (setId == null) "New set" else "Edit vocabulary",
        onBack = {
            if (state.aiRunning) {
                vm.cancelAi()
            } else if (state.dirty && !state.missing) {
                discard = true
            } else {
                onBack()
            }
        },
        snackbarHostState = snackbar,
        actions = {
            if (!state.missing) {
                IconButton(
                    onClick = { showAiDialog = true },
                    enabled = !state.saving && !state.loading && !state.aiRunning,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "AI assistant",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                TextButton(
                    onClick = vm::save,
                    enabled = !state.saving && !state.loading && !state.aiRunning,
                ) {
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Vocabulary (${state.cards.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Serif,
                        )
                        FilledTonalButton(
                            onClick = { showAiDialog = true },
                            enabled = !state.aiRunning && !state.saving,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("AI Assist", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Text(
                        "Each card has $labelA, $labelB, and optional notes.",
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
                        languageAName = labelA,
                        languageBName = labelB,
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

    if (showAiDialog) {
        AiAssistDialog(
            aiConfig = aiConfig,
            languageAName = labelA,
            languageBName = labelB,
            lautschriftTarget = lautschriftTarget,
            onLautschriftTargetChange = { lautschriftTarget = it },
            onSelectAction = { action ->
                showAiDialog = false
                vm.runAi(action, lautschriftTarget)
            },
            onOpenSettings = {
                showAiDialog = false
                onOpenSettings()
            },
            onDismiss = { showAiDialog = false },
        )
    }

    if (state.aiRunning) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("AI Assistant", fontFamily = FontFamily.Serif) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Text(
                        state.aiProgress ?: "Working with AI…",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = vm::cancelAi) {
                    Text("Cancel")
                }
            },
        )
    }

    state.aiPreview?.let { preview ->
        AiPreviewDialog(
            preview = preview,
            languageAName = preview.updatedLanguageAName ?: labelA,
            languageBName = preview.updatedLanguageBName ?: labelB,
            onApply = vm::applyAiPreview,
            onDismiss = vm::dismissAiPreview,
        )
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
private fun AiAssistDialog(
    aiConfig: AiConfig,
    languageAName: String,
    languageBName: String,
    lautschriftTarget: LautschriftTarget,
    onLautschriftTargetChange: (LautschriftTarget) -> Unit,
    onSelectAction: (AiVocabAction) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text("AI Vocabulary Assistant", fontFamily = FontFamily.Serif)
            }
        },
        text = {
            if (!aiConfig.isConfigured) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Add an API key from any AI provider (OpenAI, Claude, Gemini, OpenRouter, Groq, or a custom endpoint) in Settings to use AI tools.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "${aiConfig.providerDisplayName} \u00b7 ${aiConfig.model}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onOpenSettings,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Settings", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    AiActionOptionCard(
                        icon = Icons.AutoMirrored.Filled.FactCheck,
                        title = "Fix & verify everything",
                        description = "Check spelling, accents, capitalization, articles, translations, and notes across all cards.",
                        onClick = { onSelectAction(AiVocabAction.FIX_ALL) },
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Filled.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Add Lautschrift to notes",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "Add IPA phonetic transcription to each card's notes while keeping existing notes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                "Lautschrift for:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilterChip(
                                    selected = lautschriftTarget == LautschriftTarget.LANGUAGE_A,
                                    onClick = { onLautschriftTargetChange(LautschriftTarget.LANGUAGE_A) },
                                    label = {
                                        Text(
                                            languageAName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                FilterChip(
                                    selected = lautschriftTarget == LautschriftTarget.LANGUAGE_B,
                                    onClick = { onLautschriftTargetChange(LautschriftTarget.LANGUAGE_B) },
                                    label = {
                                        Text(
                                            languageBName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                FilterChip(
                                    selected = lautschriftTarget == LautschriftTarget.BOTH,
                                    onClick = { onLautschriftTargetChange(LautschriftTarget.BOTH) },
                                    label = { Text("Both", maxLines = 1) },
                                )
                            }
                            FilledTonalButton(
                                onClick = { onSelectAction(AiVocabAction.ADD_LAUTSCHRIFT) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Add Lautschrift")
                            }
                        }
                    }

                    AiActionOptionCard(
                        icon = Icons.Filled.AutoAwesome,
                        title = "Fix everything & add Lautschrift",
                        description = "Run both checks together in one step.",
                        onClick = { onSelectAction(AiVocabAction.FIX_AND_LAUTSCHRIFT) },
                    )
                }
            }
        },
        confirmButton = {
            if (!aiConfig.isConfigured) {
                Button(onClick = onOpenSettings) {
                    Text("Open Settings")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun AiActionOptionCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AiPreviewDialog(
    preview: AiEditPreview,
    languageAName: String,
    languageBName: String,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review AI changes", fontFamily = FontFamily.Serif) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = buildString {
                        if (preview.diffs.isNotEmpty()) {
                            append("${preview.diffs.size} ${if (preview.diffs.size == 1) "card" else "cards"} updated")
                        } else {
                            append("Language names updated")
                        }
                        append(" \u00b7 ${preview.providerLabel}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (preview.updatedLanguageAName != null || preview.updatedLanguageBName != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Languages: $languageAName \u2194 $languageBName",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    preview.diffs.forEach { diff ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    "Card ${diff.cardNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (diff.changedA) {
                                    DiffFieldRow(languageAName, diff.before.languageA, diff.after.languageA)
                                } else if (diff.after.languageA.isNotBlank()) {
                                    Text(
                                        diff.after.languageA,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (diff.changedB) {
                                    DiffFieldRow(languageBName, diff.before.languageB, diff.after.languageB)
                                }
                                if (diff.changedNotes) {
                                    DiffFieldRow("Notes", diff.before.notes, diff.after.notes)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onApply) {
                Text("Apply changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Discard")
            }
        },
    )
}

@Composable
private fun DiffFieldRow(label: String, before: String, after: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (before.isNotBlank()) {
            Text(
                before,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textDecoration = TextDecoration.LineThrough,
            )
        }
        Text(
            after.ifBlank { "(cleared)" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Medium,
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
                placeholder = { Text("Hint, example, Lautschrift, gender…") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }
}
