package com.fossquiz.app.ui.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.fossquiz.app.update.AvailableUpdate
import com.fossquiz.app.update.UpdateChecker
import kotlinx.coroutines.launch

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val update: AvailableUpdate) : UpdateUiState
    data class Downloading(val update: AvailableUpdate, val progress: Float) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

@Composable
fun UpdateSection(
    checker: UpdateChecker,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var showTokenDialog by remember { mutableStateOf(false) }
    var tokenDraft by remember { mutableStateOf(checker.savedToken()) }
    var pendingInstall by remember { mutableStateOf<AvailableUpdate?>(null) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val update = pendingInstall
        pendingInstall = null
        if (update != null && checker.canRequestPackageInstalls()) {
            scope.launch { downloadAndInstall(checker, update) { state = it; downloadProgress = (it as? UpdateUiState.Downloading)?.progress ?: downloadProgress } }
        } else if (update != null) {
            state = UpdateUiState.Error("Install permission is still off. Enable it, then try again.")
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Updates", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif)
        Text(
            "Installed ${checker.currentVersionName()} (${checker.currentVersionCode()}) · ${checker.repository()}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (val current = state) {
            UpdateUiState.Idle -> Unit
            UpdateUiState.Checking -> Text("Checking GitHub releases…")
            UpdateUiState.UpToDate -> Text("You're on the latest release.")
            is UpdateUiState.Available -> {
                Text("Update ${current.update.versionName} is available.")
                if (current.update.releaseNotes.isNotBlank()) {
                    Text(
                        current.update.releaseNotes.take(400),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = {
                        if (!checker.canRequestPackageInstalls()) {
                            pendingInstall = current.update
                            permissionLauncher.launch(checker.installPermissionSettingsIntent())
                        } else {
                            scope.launch {
                                downloadAndInstall(checker, current.update) {
                                    state = it
                                    if (it is UpdateUiState.Downloading) downloadProgress = it.progress
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Download and install") }
            }
            is UpdateUiState.Downloading -> {
                Text("Downloading ${current.update.versionName}…")
                LinearProgressIndicator(
                    progress = { current.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is UpdateUiState.Error -> Text(current.message, color = MaterialTheme.colorScheme.error)
        }
        OutlinedButton(
            onClick = {
                scope.launch {
                    state = UpdateUiState.Checking
                    val result = checker.checkForUpdate()
                    state = result.fold(
                        onSuccess = { update ->
                            if (update == null) UpdateUiState.UpToDate
                            else UpdateUiState.Available(update)
                        },
                        onFailure = { UpdateUiState.Error(it.message ?: "Update check failed.") },
                    )
                }
            },
            enabled = state !is UpdateUiState.Checking && state !is UpdateUiState.Downloading,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Check for updates") }
        TextButton(onClick = {
            tokenDraft = checker.savedToken()
            showTokenDialog = true
        }) {
            Text("GitHub token for private updates")
        }
    }

    if (showTokenDialog) {
        AlertDialog(
            onDismissRequest = { showTokenDialog = false },
            title = { Text("GitHub token", fontFamily = FontFamily.Serif) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Private repos need a fine-grained personal access token with Contents: Read on ${checker.repository()}.",
                    )
                    OutlinedTextField(
                        value = tokenDraft,
                        onValueChange = { tokenDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Token") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    checker.saveToken(tokenDraft)
                    showTokenDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showTokenDialog = false }) { Text("Cancel") }
            },
        )
    }
}

private suspend fun downloadAndInstall(
    checker: UpdateChecker,
    update: AvailableUpdate,
    setState: (UpdateUiState) -> Unit,
) {
    setState(UpdateUiState.Downloading(update, 0f))
    try {
        val file = checker.downloadApk(update) { progress ->
            setState(UpdateUiState.Downloading(update, progress))
        }
        checker.installApk(file)
        setState(UpdateUiState.Available(update))
    } catch (error: Exception) {
        setState(UpdateUiState.Error(error.message ?: "Download failed."))
    }
}
