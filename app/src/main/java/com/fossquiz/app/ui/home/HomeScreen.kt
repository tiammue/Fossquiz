package com.fossquiz.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.fossquiz.app.data.LibrarySet
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.server.WebServerManager
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import com.fossquiz.app.ui.formatUpdated
import com.fossquiz.app.ui.update.UpdateSection
import com.fossquiz.app.update.UpdateChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeState(
    val loaded: Boolean = false,
    val sets: List<LibrarySet> = emptyList(),
)

class HomeViewModel(private val repository: StudyRepository) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Seed before the first library emission so the home screen doesn't flash empty.
            runCatching { repository.seedSampleIfEmpty() }.onFailure { /* ignore */ }
            repository.observeLibrary().collect { sets ->
                _state.update { it.copy(loaded = true, sets = sets) }
            }
        }
    }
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
    updateChecker: UpdateChecker,
    nav: NavHostController,
    onOpenSet: (String) -> Unit,
    onCreate: () -> Unit,
    onImport: () -> Unit,
    onWebServer: () -> Unit,
) {
    val vm = viewModel { HomeViewModel(repository) }
    val state by vm.state.collectAsState()
    val serverState by WebServerManager.state.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var query by remember { mutableStateOf("") }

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
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreate) {
                Icon(Icons.Filled.Add, contentDescription = "New set")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding() + 18.dp,
                bottom = padding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Fossquiz", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Study sets that stay on this device.",
                    modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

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
                                    color = Color(0xFF1F6B4A),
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
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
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

                Row(modifier = Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onImport) {
                        Icon(Icons.Filled.FileUpload, contentDescription = null)
                        Text("Import", modifier = Modifier.padding(start = 8.dp))
                    }
                    TextButton(onClick = onWebServer) {
                        Icon(Icons.Filled.Computer, contentDescription = null)
                        Text("Web Server", modifier = Modifier.padding(start = 8.dp))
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
                else -> items(filtered, key = { it.set.id }) { library ->
                    SetCard(library, onClick = { onOpenSet(library.set.id) })
                }
            }
            item {
                Text(
                    "Nothing is uploaded to the cloud. Sets live in a database on this phone.",
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                UpdateSection(updateChecker)
            }
        }
    }
}

@Composable
private fun SetCard(library: LibrarySet, onClick: () -> Unit) {
    val accentIndex = library.set.id.hashCode().mod(Accents.size).let { if (it < 0) it + Accents.size else it }
    val count = library.cards.size
    val termLabel = if (count == 1) "1 card" else "$count cards"
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().clip(shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .fillMaxHeight()
                    .background(Accents[accentIndex]),
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                Text(
                    library.set.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Serif,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (library.set.description.isNotBlank()) {
                    Text(
                        library.set.description,
                        modifier = Modifier.padding(top = 4.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "$termLabel · ${formatUpdated(library.set.updatedAt)}",
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
