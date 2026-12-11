package com.fossquiz.app.ui.basics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.fossquiz.app.basics.BasicsIcon
import com.fossquiz.app.basics.BasicsLanguage
import com.fossquiz.app.basics.BasicsPairPrefs
import com.fossquiz.app.basics.BasicsRepository
import com.fossquiz.app.basics.BasicsSection
import com.fossquiz.app.basics.BasicsTopic
import com.fossquiz.app.ui.AppScaffold

internal fun BasicsIcon.toImageVector(): ImageVector = when (this) {
    BasicsIcon.PALETTE -> Icons.Filled.Palette
    BasicsIcon.NUMBERS -> Icons.Filled.Pin
    BasicsIcon.PERSON -> Icons.Filled.People
    BasicsIcon.CALENDAR -> Icons.Filled.CalendarMonth
    BasicsIcon.HELP -> Icons.AutoMirrored.Filled.HelpOutline
    BasicsIcon.SCHEDULE -> Icons.Filled.Schedule
    BasicsIcon.SPELLCHECK -> Icons.Filled.Spellcheck
    BasicsIcon.ARTICLE -> Icons.AutoMirrored.Filled.MenuBook
    BasicsIcon.LINK -> Icons.Filled.Link
    BasicsIcon.COMPARE -> Icons.AutoMirrored.Filled.CompareArrows
}

@Composable
fun BasicsRoute(
    onBack: () -> Unit,
    onOpenTopic: (topicId: String, fromLang: BasicsLanguage, toLang: BasicsLanguage) -> Unit,
) {
    val context = LocalContext.current
    val initialPair = remember { BasicsPairPrefs.loadPair(context) }
    var fromLang by remember { mutableStateOf(initialPair.first) }
    var toLang by remember { mutableStateOf(initialPair.second) }

    fun updatePair(nextFrom: BasicsLanguage, nextTo: BasicsLanguage) {
        val (resolvedFrom, resolvedTo) = if (nextFrom == nextTo) {
            toLang to fromLang
        } else {
            nextFrom to nextTo
        }
        fromLang = resolvedFrom
        toLang = resolvedTo
        BasicsPairPrefs.savePair(context, resolvedFrom, resolvedTo)
    }

    val basicsTopics = remember(fromLang, toLang) {
        BasicsRepository.basicsTopics(fromLang, toLang)
    }
    val grammarTopics = remember(fromLang, toLang) {
        BasicsRepository.grammarTopics(fromLang, toLang)
    }

    AppScaffold(
        title = "Basics & Grammar",
        onBack = onBack,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding() + 6.dp,
                bottom = padding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LanguagePairSelectorCard(
                    fromLang = fromLang,
                    toLang = toLang,
                    onSelectFrom = { chosen ->
                        if (chosen == toLang) {
                            updatePair(chosen, fromLang)
                        } else {
                            updatePair(chosen, toLang)
                        }
                    },
                    onSelectTo = { chosen ->
                        if (chosen == fromLang) {
                            updatePair(toLang, chosen)
                        } else {
                            updatePair(fromLang, chosen)
                        }
                    },
                    onSwap = { updatePair(toLang, fromLang) },
                )
            }

            // Section 1: Core Basics
            item {
                SectionHeader(
                    title = "Basics",
                    badge = "${basicsTopics.size} topics",
                    subtitle = "Core everyday foundations for ${fromLang.displayName} \u2192 ${toLang.displayName}",
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            items(basicsTopics, key = { "basics_${it.id}" }) { topic ->
                TopicMenuCard(
                    topic = topic,
                    isGrammar = false,
                    onClick = { onOpenTopic(topic.id, fromLang, toLang) },
                )
            }

            // Section 2: Grammar
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeader(
                    title = "Grammar",
                    badge = toLang.displayName,
                    subtitle = "Tempus, word endings, articles, prepositions & core rules for ${toLang.displayName}",
                    accentColor = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            items(grammarTopics, key = { "grammar_${it.id}" }) { topic ->
                TopicMenuCard(
                    topic = topic,
                    isGrammar = true,
                    onClick = { onOpenTopic(topic.id, fromLang, toLang) },
                )
            }
        }
    }
}

@Composable
private fun LanguagePairSelectorCard(
    fromLang: BasicsLanguage,
    toLang: BasicsLanguage,
    onSelectFrom: (BasicsLanguage) -> Unit,
    onSelectTo: (BasicsLanguage) -> Unit,
    onSwap: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "LANGUAGE PAIR",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LanguageDropdownPill(
                    label = "From",
                    selected = fromLang,
                    onSelected = onSelectFrom,
                    modifier = Modifier.weight(1f),
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                ) {
                    IconButton(
                        onClick = onSwap,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = "Swap languages",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                LanguageDropdownPill(
                    label = "Learning",
                    selected = toLang,
                    onSelected = onSelectTo,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = "Basics adapt to any pair \u00b7 Grammar rules tailor to ${toLang.displayName}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LanguageDropdownPill(
    label: String,
    selected: BasicsLanguage,
    onSelected: (BasicsLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = selected.shortBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                        Text(
                            text = selected.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Choose $label language",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            BasicsLanguage.entries.forEach { lang ->
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = lang.shortBadge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${lang.displayName} (${lang.nativeName})",
                                fontWeight = if (lang == selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelected(lang)
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    badge: String,
    subtitle: String,
    accentColor: Color,
    containerColor: Color,
    contentColor: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = containerColor,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TopicMenuCard(
    topic: BasicsTopic,
    isGrammar: Boolean,
    onClick: () -> Unit,
) {
    val accent = if (isGrammar) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val iconContainer = if (isGrammar) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    }

    val previewColors = remember(topic.cards) {
        topic.cards.mapNotNull { it.colorHex }.take(6)
    }

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = iconContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = topic.icon.toImageVector(),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (topic.section == BasicsSection.GRAMMAR && topic.rules.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                        ) {
                            Text(
                                text = "Guide",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Text(
                    text = topic.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(
                        text = "${topic.cards.size} cards",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                    if (topic.subGroups.isNotEmpty()) {
                        Text(
                            text = "\u00b7 ${topic.subGroups.size} subtopics",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (previewColors.isNotEmpty()) {
                        Spacer(Modifier.width(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            previewColors.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(
                                            0.5.dp,
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                            CircleShape,
                                        ),
                                )
                            }
                        }
                    }
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open ${topic.title}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
