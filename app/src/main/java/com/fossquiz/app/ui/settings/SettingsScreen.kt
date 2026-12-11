package com.fossquiz.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fossquiz.app.ai.AiApiFormat
import com.fossquiz.app.ai.AiClient
import com.fossquiz.app.ai.AiConfig
import com.fossquiz.app.ai.AiProviderPreset
import com.fossquiz.app.ai.AiSettingsManager
import com.fossquiz.app.data.AppSettings
import com.fossquiz.app.data.ThemeMode
import com.fossquiz.app.server.WebServerManager
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.update.UpdateSection
import com.fossquiz.app.update.UpdateChecker
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    appSettings: AppSettings,
    aiSettingsManager: AiSettingsManager,
    aiClient: AiClient,
    updateChecker: UpdateChecker,
    onBack: () -> Unit,
    onWebServer: () -> Unit,
) {
    val themeMode by appSettings.themeMode.collectAsState()
    val savedAiConfig by aiSettingsManager.config.collectAsState()
    val serverState by WebServerManager.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedPreset by remember(savedAiConfig.providerId) {
        mutableStateOf(savedAiConfig.preset)
    }
    var apiKey by remember(savedAiConfig.providerId, savedAiConfig.apiKey) {
        mutableStateOf(savedAiConfig.apiKey)
    }
    var model by remember(savedAiConfig.providerId, savedAiConfig.model) {
        mutableStateOf(savedAiConfig.model)
    }
    var baseUrl by remember(savedAiConfig.providerId, savedAiConfig.baseUrl) {
        mutableStateOf(savedAiConfig.baseUrl)
    }
    var apiFormat by remember(savedAiConfig.providerId, savedAiConfig.apiFormat) {
        mutableStateOf(savedAiConfig.apiFormat)
    }

    var providerMenuOpen by remember { mutableStateOf(false) }
    var showApiKey by remember { mutableStateOf(false) }
    var showAdvancedEndpoint by remember { mutableStateOf(selectedPreset == AiProviderPreset.CUSTOM) }
    var testingConnection by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val draftConfig = AiConfig(
        providerId = selectedPreset.id,
        apiKey = apiKey.trim(),
        baseUrl = baseUrl.trim(),
        model = model.trim(),
        apiFormat = apiFormat,
    )
    val hasUnsavedAiChanges = draftConfig != savedAiConfig

    AppScaffold(
        title = "Settings",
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
                        top = padding.calculateTopPadding() + 4.dp,
                        bottom = padding.calculateBottomPadding() + 32.dp,
                    ),
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. AI Assistant & API Key
            SettingsCard(
                icon = Icons.Filled.AutoAwesome,
                title = "AI Assistant",
                subtitle = if (savedAiConfig.isConfigured) {
                    "Configured \u00b7 ${savedAiConfig.providerDisplayName} (${savedAiConfig.model})"
                } else {
                    "Add an API key from any AI provider to fix vocabulary and add Lautschrift."
                },
            ) {
                ExposedDropdownMenuBox(
                    expanded = providerMenuOpen,
                    onExpandedChange = { providerMenuOpen = !providerMenuOpen },
                ) {
                    OutlinedTextField(
                        value = selectedPreset.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Provider") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerMenuOpen) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    ExposedDropdownMenu(
                        expanded = providerMenuOpen,
                        onDismissRequest = { providerMenuOpen = false },
                    ) {
                        AiProviderPreset.entries.forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            preset.displayName,
                                            fontWeight = if (preset == selectedPreset) FontWeight.Bold else FontWeight.Normal,
                                        )
                                        if (preset.defaultModel.isNotBlank()) {
                                            Text(
                                                preset.defaultModel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    providerMenuOpen = false
                                    selectedPreset = preset
                                    val savedForPreset = aiSettingsManager.savedConfigForProvider(preset)
                                    apiKey = savedForPreset.apiKey
                                    model = savedForPreset.model
                                    baseUrl = savedForPreset.baseUrl
                                    apiFormat = savedForPreset.apiFormat
                                    showAdvancedEndpoint = preset == AiProviderPreset.CUSTOM
                                    testResult = null
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = {
                        apiKey = it
                        testResult = null
                    },
                    label = { Text("API Key") },
                    placeholder = { Text(selectedPreset.keyHint) },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password,
                    ),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showApiKey) "Hide API key" else "Show API key",
                                )
                            }
                            if (apiKey.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        apiKey = ""
                                        testResult = null
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Clear API key",
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )

                OutlinedTextField(
                    value = model,
                    onValueChange = {
                        model = it
                        testResult = null
                    },
                    label = { Text("Model") },
                    placeholder = {
                        Text(selectedPreset.defaultModel.ifBlank { "e.g. gpt-4o-mini, claude-haiku-4-5" })
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )

                if (selectedPreset != AiProviderPreset.CUSTOM) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvancedEndpoint = !showAdvancedEndpoint }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Endpoint & API format",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = if (showAdvancedEndpoint) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                AnimatedVisibility(visible = showAdvancedEndpoint || selectedPreset == AiProviderPreset.CUSTOM) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = {
                                baseUrl = it
                                testResult = null
                            },
                            label = { Text("Base URL") },
                            placeholder = { Text("https://api.example.com/v1") },
                            supportingText = {
                                Text("Works with any OpenAI-compatible, Anthropic, or Gemini endpoint.")
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Uri,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "API format",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AiApiFormat.entries.forEach { format ->
                                    FilterChip(
                                        selected = apiFormat == format,
                                        onClick = {
                                            apiFormat = format
                                            testResult = null
                                        },
                                        label = {
                                            Text(
                                                when (format) {
                                                    AiApiFormat.OPENAI_COMPATIBLE -> "OpenAI"
                                                    AiApiFormat.ANTHROPIC -> "Anthropic"
                                                    AiApiFormat.GEMINI -> "Gemini"
                                                },
                                                maxLines = 1,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                testResult?.let { (ok, message) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (ok) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (ok) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ok) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            aiSettingsManager.saveConfig(draftConfig)
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                snackbar.showSnackbar(
                                    if (draftConfig.apiKey.isBlank()) "AI API key cleared"
                                    else "AI settings saved (${draftConfig.providerDisplayName})",
                                )
                            }
                        },
                        enabled = hasUnsavedAiChanges || (draftConfig.isConfigured && !savedAiConfig.isConfigured),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Save")
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                testingConnection = true
                                testResult = null
                                val result = aiClient.testConnection(draftConfig)
                                testingConnection = false
                                testResult = result.fold(
                                    onSuccess = {
                                        aiSettingsManager.saveConfig(draftConfig)
                                        true to "Connected to ${draftConfig.providerDisplayName} (${draftConfig.model}) and saved."
                                    },
                                    onFailure = { error ->
                                        false to (error.message ?: "Connection failed.")
                                    },
                                )
                            }
                        },
                        enabled = !testingConnection && draftConfig.isConfigured,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (testingConnection) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Testing…")
                        } else {
                            Text("Test key")
                        }
                    }
                }

                if (savedAiConfig.apiKey.isNotBlank()) {
                    TextButton(
                        onClick = {
                            aiSettingsManager.clearActiveApiKey()
                            apiKey = ""
                            testResult = null
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                snackbar.showSnackbar("Removed saved API key")
                            }
                        },
                    ) {
                        Text("Remove saved API key", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // 2. Appearance
            SettingsCard(
                icon = Icons.Filled.Palette,
                title = "Appearance",
                subtitle = "Choose light, dark, or match your device theme.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { appSettings.setThemeMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 3. Web Server
            Surface(
                onClick = onWebServer,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (serverState.isRunning) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Computer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Web Server",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Serif,
                            )
                            if (serverState.isRunning) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(8.dp),
                                ) {}
                            }
                        }
                        Text(
                            text = if (serverState.isRunning) {
                                val url = serverState.urls.firstOrNull() ?: "http://localhost:${serverState.port}"
                                "Active at $url"
                            } else {
                                "Import files and study from a computer on your Wi-Fi"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open Web Server",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 4. Updates
            SettingsCard(
                icon = Icons.Filled.SystemUpdate,
                title = "Updates",
            ) {
                UpdateSection(checker = updateChecker, showHeader = false)
            }

            // 5. Privacy & About
            SettingsCard(
                icon = Icons.Filled.Info,
                title = "Privacy & Storage",
            ) {
                Text(
                    "Sets live in a local database on this device. Nothing is uploaded to the cloud automatically; vocabulary is only sent to your configured AI provider when you explicitly trigger an AI action.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Text(
                    "Fossquiz ${updateChecker.currentVersionName()} (${updateChecker.currentVersionCode()})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Serif,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            content()
        }
    }
}
