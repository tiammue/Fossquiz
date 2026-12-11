package com.fossquiz.app.ui.basics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fossquiz.app.basics.BasicsLanguage
import com.fossquiz.app.basics.BasicsPairPrefs
import com.fossquiz.app.basics.BasicsRepository
import com.fossquiz.app.basics.BasicsSection
import com.fossquiz.app.basics.GrammarRule
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.ModeCard
import com.fossquiz.app.ui.VocabRow
import kotlinx.coroutines.launch

@Composable
fun BasicsTopicRoute(
    repository: StudyRepository,
    topicId: String,
    initialFromCode: String,
    initialToCode: String,
    onBack: () -> Unit,
    onOpenSavedSet: (String) -> Unit,
    onStudy: (mode: String, topicId: String, from: BasicsLanguage, to: BasicsLanguage, subGroupId: String?) -> Unit,
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var fromLang by remember(initialFromCode) { mutableStateOf(BasicsLanguage.fromCode(initialFromCode)) }
    var toLang by remember(initialToCode) { mutableStateOf(BasicsLanguage.fromCode(initialToCode)) }
    var selectedSubGroup by remember(topicId, fromLang, toLang) { mutableStateOf<String?>(null) }
    var rulesExpanded by remember(topicId) { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }

    val topic = remember(topicId, fromLang, toLang) {
        BasicsRepository.topicById(topicId, fromLang, toLang)
    }

    AppScaffold(
        title = topic?.title ?: "Basics",
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            if (topic != null) {
                IconButton(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            try {
                                val imported = BasicsRepository.toImportedSet(topic, fromLang, toLang, selectedSubGroup)
                                val ids = repository.importAll(listOf(imported))
                                val savedId = ids.firstOrNull()
                                snackbar.currentSnackbarData?.dismiss()
                                val res = snackbar.showSnackbar(
                                    message = "Saved \u201c${imported.title}\u201d to your library",
                                    actionLabel = if (savedId != null) "Open" else null,
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed && savedId != null) {
                                    onOpenSavedSet(savedId)
                                }
                            } catch (_: Exception) {
                                snackbar.showSnackbar("Couldn't save that set.")
                            } finally {
                                saving = false
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.BookmarkAdd,
                        contentDescription = "Save to my sets",
                    )
                }
            }
        },
    ) { padding ->
        if (topic == null) {
            EmptyMessage(
                title = "Topic not found",
                body = "This basics topic could not be loaded.",
                modifier = Modifier.padding(padding),
                actionLabel = "Back",
                onAction = onBack,
            )
            return@AppScaffold
        }

        val activeCards = remember(topic, selectedSubGroup) {
            topic.cardsForSubGroup(selectedSubGroup)
        }
        val canStudy = activeCards.isNotEmpty()
        val canMatch = activeCards.size >= 2
        val isGrammar = topic.section == BasicsSection.GRAMMAR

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
            // Header card: language pair + description + optional swap for vocabulary topics
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isGrammar) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isGrammar) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                ) {
                                    Text(
                                        text = "${fromLang.displayName} \u2192 ${toLang.displayName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isGrammar) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Text(
                                    text = "${activeCards.size} cards",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (!isGrammar) {
                                TextButton(
                                    onClick = {
                                        val nextFrom = toLang
                                        val nextTo = fromLang
                                        fromLang = nextFrom
                                        toLang = nextTo
                                        BasicsPairPrefs.savePair(context, nextFrom, nextTo)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapHoriz,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Swap", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        Text(
                            text = topic.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Sub-group filter chips (e.g., Presente / Indefinido / Imperfecto / Futuro or 0-10 / 11-20 / Tens)
            if (topic.subGroups.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSubGroup == null,
                                onClick = { selectedSubGroup = null },
                                label = { Text("All (${topic.cards.size})") },
                            )
                        }
                        items(topic.subGroups, key = { it.id }) { group ->
                            val count = topic.cards.count { it.subGroupId == group.id }
                            FilterChip(
                                selected = selectedSubGroup == group.id,
                                onClick = {
                                    selectedSubGroup = if (selectedSubGroup == group.id) null else group.id
                                },
                                label = { Text("${group.label} ($count)") },
                            )
                        }
                    }
                }
            }

            // 4 Study Modes
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ModeCard(
                        title = "Flashcards",
                        subtitle = "Flip & swipe cards",
                        icon = Icons.Filled.Style,
                        enabled = canStudy,
                        onClick = { onStudy("flash", topic.id, fromLang, toLang, selectedSubGroup) },
                        modifier = Modifier.weight(1f),
                    )
                    ModeCard(
                        title = "Learn",
                        subtitle = "Practice with feedback",
                        icon = Icons.Filled.School,
                        enabled = canStudy,
                        onClick = { onStudy("learn", topic.id, fromLang, toLang, selectedSubGroup) },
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
                        onClick = { onStudy("match", topic.id, fromLang, toLang, selectedSubGroup) },
                        modifier = Modifier.weight(1f),
                    )
                    ModeCard(
                        title = "Test",
                        subtitle = "Check what stuck",
                        icon = Icons.Filled.Quiz,
                        enabled = canStudy,
                        onClick = { onStudy("test", topic.id, fromLang, toLang, selectedSubGroup) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Grammar Reference / Cheat Sheet Rules
            if (topic.rules.isNotEmpty()) {
                item {
                    Surface(
                        onClick = { rulesExpanded = !rulesExpanded },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Grammar Quick Guide (${topic.rules.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Serif,
                                )
                            }
                            Icon(
                                imageVector = if (rulesExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (rulesExpanded) "Collapse guide" else "Expand guide",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (rulesExpanded) {
                    items(topic.rules, key = { it.title }) { rule ->
                        GrammarRuleCard(rule = rule)
                    }
                }
            }

            // Card List Preview
            item {
                Text(
                    text = if (isGrammar) "Practice Drills (${activeCards.size})" else "Vocabulary (${activeCards.size})",
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Serif,
                )
                Text(
                    text = "${fromLang.displayName} \u00b7 ${toLang.displayName} \u00b7 Tap bookmark above to save as an editable set",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            items(activeCards, key = { it.id }) { card ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (card.colorHex != null) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(card.colorHex))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                        CircleShape,
                                    ),
                            )
                        }
                        VocabRow(
                            languageA = card.languageA,
                            languageB = card.languageB,
                            notes = card.notes,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GrammarRuleCard(rule: GrammarRule) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = rule.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = rule.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (rule.tableHeader.isNotEmpty() && rule.tableRows.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                    ) {
                        // Header row
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rule.tableHeader.forEachIndexed { idx, col ->
                                Text(
                                    text = col,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.widthIn(min = if (idx == 0) 96.dp else 76.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        rule.tableRows.forEachIndexed { rowIdx, cells ->
                            val rowBg = if (rowIdx % 2 == 1) {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                            } else {
                                Color.Transparent
                            }
                            Row(
                                modifier = Modifier
                                    .background(rowBg)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                cells.forEachIndexed { colIdx, cell ->
                                    Text(
                                        text = cell,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (colIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.widthIn(min = if (colIdx == 0) 96.dp else 76.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (rule.examples.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    rule.examples.forEach { (lhs, rhs) ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            ) {
                                Text(
                                    text = lhs,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Text(
                                text = "\u2192 $rhs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
