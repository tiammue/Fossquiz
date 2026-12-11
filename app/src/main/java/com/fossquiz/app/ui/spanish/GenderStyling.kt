package com.fossquiz.app.ui.spanish

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fossquiz.app.spanish.GrammaticalGender
import com.fossquiz.app.spanish.ReviewStage
import com.fossquiz.app.spanish.SentenceWordGloss
import com.fossquiz.app.spanish.SpanishArticle
import com.fossquiz.app.spanish.VocabItem

data class SubtleTint(
    val container: Color,
    val content: Color,
    val border: Color,
)

/**
 * Subtle, theme-aware color tokens for Spanish grammatical gender coding on articles only:
 * - Masculine (el / los): cool blue tint
 * - Feminine (la / las): warm coral / amber tint
 * - Irregular rule-breakers (e.g., el problema, el agua, la mano): purple badge
 */
object GenderColors {
    @Composable
    private fun isDarkPalette(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

    @Composable
    fun articleTint(article: SpanishArticle): SubtleTint {
        val dark = isDarkPalette()
        return when (article.gender) {
            GrammaticalGender.MASCULINE -> if (dark) {
                SubtleTint(
                    container = Color(0xFF1D334A),
                    content = Color(0xFFA3C9F0),
                    border = Color(0xFF3A5F85),
                )
            } else {
                SubtleTint(
                    container = Color(0xFFDCEAF8),
                    content = Color(0xFF1B4973),
                    border = Color(0xFFA7C6E6),
                )
            }
            GrammaticalGender.FEMININE -> if (dark) {
                SubtleTint(
                    container = Color(0xFF47281C),
                    content = Color(0xFFF5B89A),
                    border = Color(0xFF824933),
                )
            } else {
                SubtleTint(
                    container = Color(0xFFFBE6DA),
                    content = Color(0xFF963D1E),
                    border = Color(0xFFE7B89E),
                )
            }
        }
    }

    @Composable
    fun ruleBreakerTint(): SubtleTint {
        val dark = isDarkPalette()
        return if (dark) {
            SubtleTint(
                container = Color(0xFF34244C),
                content = Color(0xFFD1B7F7),
                border = Color(0xFF62478C),
            )
        } else {
            SubtleTint(
                container = Color(0xFFEDE4FA),
                content = Color(0xFF5A318C),
                border = Color(0xFFCBB5EB),
            )
        }
    }

    @Composable
    fun cognateTint(): SubtleTint {
        val dark = isDarkPalette()
        return if (dark) {
            SubtleTint(
                container = Color(0xFF163D2D),
                content = Color(0xFF96DBB8),
                border = Color(0xFF2D6E52),
            )
        } else {
            SubtleTint(
                container = Color(0xFFD9F0E3),
                content = Color(0xFF16573A),
                border = Color(0xFF9FD4B8),
            )
        }
    }

    @Composable
    fun accentWarningTint(): SubtleTint {
        val dark = isDarkPalette()
        return if (dark) {
            SubtleTint(
                container = Color(0xFF423212),
                content = Color(0xFFF7D58B),
                border = Color(0xFF7D5F24),
            )
        } else {
            SubtleTint(
                container = Color(0xFFFEF2D6),
                content = Color(0xFF7D4E00),
                border = Color(0xFFE6C275),
            )
        }
    }
}

@Composable
fun ArticleTintPill(
    article: SpanishArticle,
    textStyle: TextStyle = MaterialTheme.typography.titleMedium,
    modifier: Modifier = Modifier,
) {
    val tint = GenderColors.articleTint(article)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.container,
        border = BorderStroke(1.dp, tint.border),
        modifier = modifier,
    ) {
        Text(
            text = article.text,
            style = textStyle,
            fontWeight = FontWeight.Bold,
            color = tint.content,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun RuleBreakerBadge(
    label: String = "Rule-breaker",
    modifier: Modifier = Modifier,
) {
    val tint = GenderColors.ruleBreakerTint()
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.container,
        border = BorderStroke(1.dp, tint.border),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint.content,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun CognateBadge(
    label: String = "Cognate",
    modifier: Modifier = Modifier,
) {
    val tint = GenderColors.cognateTint()
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.container,
        border = BorderStroke(1.dp, tint.border),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint.content,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun StageBadge(
    stage: ReviewStage,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = when (stage) {
        ReviewStage.STAGE_1_ARTICLE_RECOGNITION ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        ReviewStage.STAGE_2_CONTEXTUAL_CLOZE ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ReviewStage.STAGE_3_FREE_PRODUCTION ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        modifier = modifier,
    ) {
        Text(
            text = "${stage.shortLabel} \u00b7 ${stage.title}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/**
 * Canonical renderer for a Spanish vocabulary term outside cloze blanks.
 * Enforces the "never render bare nouns" invariant by always bundling the subtle
 * gender-tinted article chip together with the lemma as a single visual unit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpanishVocabTerm(
    item: VocabItem,
    textStyle: TextStyle = MaterialTheme.typography.titleLarge,
    showBadges: Boolean = true,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.align(Alignment.CenterVertically),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item.article?.let { art ->
                ArticleTintPill(article = art, textStyle = textStyle)
            }
            Text(
                text = item.lemma,
                style = textStyle,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (showBadges && item.isIrregularGender) {
            RuleBreakerBadge(modifier = Modifier.align(Alignment.CenterVertically))
        }
        if (showBadges && item.isCognate) {
            CognateBadge(modifier = Modifier.align(Alignment.CenterVertically))
        }
    }
}

enum class GlossPromptLanguage {
    SPANISH_TO_GERMAN,
    GERMAN_TO_SPANISH,
}

/**
 * Expandable word-by-word sentence gloss component.
 * Lets the learner inspect what each word in a sentence means without cluttering the prompt,
 * and protects the active cloze/target word from accidental spoilers before reveal while still
 * giving the user full control to peek if desired.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentenceWordBreakdown(
    glosses: List<SentenceWordGloss>,
    promptLanguage: GlossPromptLanguage,
    isRevealed: Boolean,
    resetKey: Any,
    modifier: Modifier = Modifier,
) {
    if (glosses.isEmpty()) return

    var expanded by remember(resetKey) { mutableStateOf(false) }
    var showAll by remember(resetKey) { mutableStateOf(false) }
    var revealedIndices by remember(resetKey) { mutableStateOf<Set<Int>>(emptySet()) }
    var targetPeekConfirmIndex by remember(resetKey) { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = { expanded = !expanded },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (expanded) "Hide word meanings" else "Word meanings",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (expanded) {
                TextButton(
                    onClick = {
                        showAll = !showAll
                        targetPeekConfirmIndex = null
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (showAll) "Tap individually" else "Show all",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isRevealed) {
                        "Tap any word to inspect its meaning and grammar note:"
                    } else {
                        "Tap any word to see what it means (target noun stays masked until you tap twice):"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    glosses.forEachIndexed { idx, gloss ->
                        val isTargetMasked = gloss.isClozeTarget && !isRevealed
                        val isWordOpen = when {
                            isRevealed && showAll -> true
                            isTargetMasked -> idx in revealedIndices
                            else -> showAll || idx in revealedIndices
                        }
                        val awaitingConfirm = isTargetMasked && targetPeekConfirmIndex == idx && !isWordOpen

                        val promptWord = when {
                            isTargetMasked && promptLanguage == GlossPromptLanguage.SPANISH_TO_GERMAN -> "[ ___ ]"
                            promptLanguage == GlossPromptLanguage.SPANISH_TO_GERMAN -> gloss.spanishWord
                            else -> gloss.germanWord
                        }
                        val meaningWord = when (promptLanguage) {
                            GlossPromptLanguage.SPANISH_TO_GERMAN -> gloss.germanWord
                            GlossPromptLanguage.GERMAN_TO_SPANISH -> gloss.spanishWord
                        }

                        Surface(
                            onClick = {
                                if (isTargetMasked && !isWordOpen) {
                                    if (targetPeekConfirmIndex == idx) {
                                        revealedIndices = revealedIndices + idx
                                        targetPeekConfirmIndex = null
                                    } else {
                                        targetPeekConfirmIndex = idx
                                    }
                                } else if (idx in revealedIndices) {
                                    revealedIndices = revealedIndices - idx
                                    targetPeekConfirmIndex = null
                                } else {
                                    revealedIndices = revealedIndices + idx
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isWordOpen -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                awaitingConfirm -> GenderColors.accentWarningTint().container
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isWordOpen -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    awaitingConfirm -> GenderColors.accentWarningTint().border
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = promptWord,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                when {
                                    isWordOpen -> {
                                        Text(
                                            text = if (isTargetMasked && promptLanguage == GlossPromptLanguage.SPANISH_TO_GERMAN) {
                                                "${gloss.spanishWord} = ${gloss.germanWord}"
                                            } else {
                                                "= $meaningWord"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (!gloss.grammarNote.isNullOrBlank()) {
                                            Text(
                                                text = gloss.grammarNote,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    awaitingConfirm -> {
                                        Text(
                                            text = "Target word \u2014 tap again to peek",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GenderColors.accentWarningTint().content,
                                        )
                                    }
                                    isTargetMasked -> {
                                        Text(
                                            text = "Target",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
