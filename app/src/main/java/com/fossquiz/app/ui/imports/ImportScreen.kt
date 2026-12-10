package com.fossquiz.app.ui.imports

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.ImportedSet
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.VocabImportException
import com.fossquiz.app.data.VocabJson
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.VocabRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ImportState(
    val pasted: String = "",
    val fileName: String? = null,
    val parsed: List<ImportedSet>? = null,
    val error: String? = null,
    val importing: Boolean = false,
    val reading: Boolean = false,
    val showPrompt: Boolean = false,
)

class ImportViewModel(private val repository: StudyRepository) : ViewModel() {
    private val _state = MutableStateFlow(ImportState())
    val state: StateFlow<ImportState> = _state.asStateFlow()

    fun updatePasted(value: String) {
        if (value.length > MAX_IMPORT_CHARS) {
            _state.update {
                it.copy(
                    pasted = value.take(MAX_IMPORT_CHARS),
                    error = "That text is too long. Cap is ${MAX_IMPORT_CHARS / 1_000_000} MB.",
                    parsed = null,
                )
            }
            return
        }
        _state.update { it.copy(pasted = value, error = null, parsed = null) }
    }

    fun togglePrompt() {
        _state.update { it.copy(showPrompt = !it.showPrompt) }
    }

    fun fail(message: String) {
        _state.update { it.copy(error = message, parsed = null, importing = false, reading = false) }
    }

    fun loadUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(reading = true, error = null, parsed = null) }
            try {
                val (name, text) = withContext(Dispatchers.IO) {
                    val display = displayName(context, uri)
                    val body = context.contentResolver.openInputStream(uri)?.use { stream ->
                        readTextCapped(stream, MAX_IMPORT_CHARS)
                    }
                    display to body
                }
                if (text == TOO_LARGE) {
                    fail("That file is too large. Cap is ${MAX_IMPORT_CHARS / 1_000_000} MB of text.")
                    return@launch
                }
                if (text.isNullOrBlank()) {
                    fail("That file is empty.")
                    return@launch
                }
                val fallback = VocabJson.fallbackTitleFromFileName(name)
                _state.update {
                    it.copy(
                        fileName = name,
                        pasted = text,
                        reading = false,
                        error = null,
                        parsed = null,
                    )
                }
                preview(fallback)
            } catch (_: Exception) {
                fail("Couldn't read that file as text.")
            }
        }
    }

    fun loadText(fileName: String?, raw: String, fallbackTitle: String) {
        if (raw.isBlank()) {
            _state.update { it.copy(fileName = fileName, error = "That file is empty.", parsed = null) }
            return
        }
        _state.update { it.copy(fileName = fileName, pasted = raw, error = null, parsed = null) }
        preview(fallbackTitle)
    }

    fun preview(fallbackTitle: String) {
        val raw = _state.value.pasted
        if (raw.isBlank()) {
            _state.update { it.copy(error = "Paste JSON or choose a file first.", parsed = null) }
            return
        }
        try {
            val sets = VocabJson.parse(raw, fallbackTitle)
            _state.update { it.copy(parsed = sets, error = null) }
        } catch (error: VocabImportException) {
            _state.update { it.copy(parsed = null, error = error.message ?: "Couldn't parse that JSON.") }
        } catch (_: Exception) {
            _state.update { it.copy(parsed = null, error = "Couldn't parse that JSON.") }
        }
    }

    fun import(onDone: (List<String>) -> Unit) {
        val sets = _state.value.parsed ?: return
        if (_state.value.importing) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true, error = null) }
            try {
                val ids = withContext(Dispatchers.IO) { repository.importAll(sets) }
                _state.update { it.copy(importing = false) }
                onDone(ids)
            } catch (_: Exception) {
                _state.update {
                    it.copy(importing = false, error = "Import failed. Try again.")
                }
            }
        }
    }
}

@Composable
fun ImportRoute(
    repository: StudyRepository,
    onBack: () -> Unit,
    onImported: (List<String>) -> Unit,
) {
    val vm = viewModel { ImportViewModel(repository) }
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var fallbackTitle by remember { mutableStateOf("Imported vocabulary") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        vm.loadUri(context.applicationContext, uri)
    }

    AppScaffold(
        title = "Import",
        onBack = onBack,
        snackbarHostState = snackbar,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding() + 28.dp,
                    ),
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Bring in a vocabulary list",
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif,
            )
            Text(
                "Use a JSON file, or ask a chat model to build one from photos and PDFs.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("From photos or PDFs", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Copy a prompt, attach your files in any chat, then paste or import the JSON it returns.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            copyPrompt(context)
                            scope.launch { snackbar.showSnackbar("Prompt copied") }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null)
                        Text("Copy LLM prompt", modifier = Modifier.padding(start = 8.dp))
                    }
                    TextButton(onClick = vm::togglePrompt) {
                        Text(if (state.showPrompt) "Hide prompt" else "Show prompt")
                    }
                    if (state.showPrompt) {
                        Text(
                            VocabJson.LLM_PROMPT,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("JSON file", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Language A, Language B, and optional notes. Older term/definition and [A, B, notes] shapes are accepted too.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            picker.launch(
                                arrayOf(
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                    "*/*",
                                ),
                            )
                        },
                        enabled = !state.reading && !state.importing,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                        Text(
                            if (state.reading) "Reading…" else "Choose JSON file",
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    state.fileName?.let { name ->
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Paste JSON", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = state.pasted,
                        onValueChange = vm::updatePasted,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 6,
                        placeholder = {
                            Text("{\n  \"languageAName\": \"Spanish\",\n  \"languageBName\": \"English\",\n  \"cards\": []\n}")
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val pasted = readClipboardText(context)
                                if (pasted.isNullOrBlank()) {
                                    scope.launch { snackbar.showSnackbar("Clipboard is empty.") }
                                } else {
                                    fallbackTitle = VocabJson.fallbackTitleFromFileName(state.fileName)
                                    vm.loadText(state.fileName, pasted, fallbackTitle)
                                }
                            },
                            enabled = !state.importing && !state.reading,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = null)
                            Text("Paste & preview", modifier = Modifier.padding(start = 6.dp), maxLines = 1)
                        }
                        if (state.pasted.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    fallbackTitle = VocabJson.fallbackTitleFromFileName(state.fileName)
                                    vm.preview(fallbackTitle)
                                },
                                enabled = !state.importing && !state.reading,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Preview", maxLines = 1)
                            }
                        }
                    }
                    if (state.pasted.isNotBlank()) {
                        TextButton(
                            onClick = { vm.updatePasted("") },
                            enabled = !state.importing && !state.reading,
                        ) {
                            Text("Clear text")
                        }
                    }
                }
            }

            state.error?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }

            state.parsed?.let { sets ->
                PreviewBlock(sets)
                val label = if (sets.size == 1) "Import set" else "Import ${sets.size} sets"
                Button(
                    onClick = { vm.import(onImported) },
                    enabled = !state.importing && !state.reading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.importing) "Importing…" else label)
                }
            }
        }
    }
}

@Composable
private fun PreviewBlock(sets: List<ImportedSet>) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val totalCards = sets.sumOf { it.cards.size }
            Text(
                "Ready to import \u00b7 ${sets.size} ${if (sets.size == 1) "set" else "sets"} \u00b7 $totalCards ${if (totalCards == 1) "card" else "cards"}",
                style = MaterialTheme.typography.titleMedium,
            )
            sets.forEach { set ->
                Text(set.title, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
                if (set.description.isNotBlank()) {
                    Text(set.description, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Text(
                    "${set.languageAName} ↔ ${set.languageBName} · " +
                        if (set.cards.size == 1) "1 card" else "${set.cards.size} cards",
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                set.cards.take(5).forEach { card ->
                    VocabRow(card.languageA, card.languageB, card.notes)
                }
                if (set.cards.size > 5) {
                    Text("And ${set.cards.size - 5} more")
                }
            }
        }
    }
}

private const val MAX_IMPORT_CHARS = 2_000_000
private const val TOO_LARGE = "__FOSSQUIZ_TOO_LARGE__"

private fun readTextCapped(stream: java.io.InputStream, maxBytes: Int): String {
    val buffer = ByteArray(8 * 1024)
    val out = java.io.ByteArrayOutputStream()
    var total = 0
    while (true) {
        val read = stream.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) return TOO_LARGE
        out.write(buffer, 0, read)
    }
    return out.toString(Charsets.UTF_8.name())
}

private fun copyPrompt(context: Context) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Fossquiz import prompt", VocabJson.LLM_PROMPT))
}

private fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

private fun displayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) return cursor.getString(index)
        }
    }
    return uri.lastPathSegment
}
