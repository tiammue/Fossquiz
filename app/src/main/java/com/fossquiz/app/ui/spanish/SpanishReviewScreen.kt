package com.fossquiz.app.ui.spanish

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fossquiz.app.spanish.FsrsScheduler
import com.fossquiz.app.spanish.GradeResult
import com.fossquiz.app.spanish.GradeStatus
import com.fossquiz.app.spanish.PartOfSpeech
import com.fossquiz.app.spanish.ReviewStage
import com.fossquiz.app.spanish.SessionConfig
import com.fossquiz.app.spanish.SessionQueueBuilder
import com.fossquiz.app.spanish.SpanishAnswerGrader
import com.fossquiz.app.spanish.SpanishArticle
import com.fossquiz.app.spanish.SpanishVocabRepository
import com.fossquiz.app.spanish.SrsRating
import com.fossquiz.app.spanish.VocabItem
import com.fossquiz.app.spanish.rememberSpanishTts
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import kotlinx.coroutines.launch
import java.time.Instant

private data class ReviewQueueEntry(
    val uid: String,
    val item: VocabItem,
    val isRequeued: Boolean = false,
)

private data class ReviewedSummaryEntry(
    val item: VocabItem,
    val outcomeLabel: String,
    val nextIntervalLabel: String,
    val wasCorrect: Boolean,
    val wasFastTracked: Boolean = false,
)

@Composable
fun SpanishReviewRoute(
    repository: SpanishVocabRepository,
    practiceAhead: Boolean = false,
    onBack: () -> Unit,
) {
    val tts = rememberSpanishTts()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var loaded by remember { mutableStateOf(false) }
    val queue = remember { mutableStateListOf<ReviewQueueEntry>() }
    val reviewedSummaries = remember { mutableStateListOf<ReviewedSummaryEntry>() }

    var index by remember { mutableIntStateOf(0) }
    var originalCount by remember { mutableIntStateOf(0) }
    var correctFirstTry by remember { mutableIntStateOf(0) }
    var fastTrackedCount by remember { mutableIntStateOf(0) }
    var articleLapseCount by remember { mutableIntStateOf(0) }
    var startedAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var sessionLogged by remember { mutableStateOf(false) }

    // Per-card interactive state
    var selectedArticle by remember { mutableStateOf<SpanishArticle?>(null) }
    var typedInput by remember { mutableStateOf("") }
    var gradeResult by remember { mutableStateOf<GradeResult?>(null) }
    var isSubmittingRating by remember { mutableStateOf(false) }

    val screenFocusRequester = remember { FocusRequester() }
    val inputFocusRequester = remember { FocusRequester() }

    LaunchedEffect(practiceAhead) {
        val snapshot = repository.getScopedSnapshot(
            config = SessionConfig(maxDueCards = 20, maxNewCards = 8),
        )
        val plan = if (practiceAhead) {
            SessionQueueBuilder.buildPracticeAheadSession(snapshot.items, limit = 10)
        } else {
            if (snapshot.dailyPlan.queue.isEmpty() && snapshot.items.isNotEmpty()) {
                SessionQueueBuilder.buildPracticeAheadSession(snapshot.items, limit = 10)
            } else {
                snapshot.dailyPlan
            }
        }
        queue.clear()
        plan.queue.forEachIndexed { idx, item ->
            queue.add(ReviewQueueEntry(uid = "${item.id}-$idx", item = item, isRequeued = false))
        }
        originalCount = plan.queue.size
        index = 0
        startedAt = System.currentTimeMillis()
        loaded = true
    }

    val currentEntry = queue.getOrNull(index)
    val currentItem = currentEntry?.item
    val currentStage = currentItem?.reviewStage ?: ReviewStage.STAGE_1_ARTICLE_RECOGNITION
    val isRevealed = gradeResult != null

    // Stage 2 & Stage 3: play Spanish audio immediately upon reveal
    LaunchedEffect(currentEntry?.uid, isRevealed) {
        if (isRevealed && currentItem != null) {
            if (currentStage == ReviewStage.STAGE_2_CONTEXTUAL_CLOZE ||
                currentStage == ReviewStage.STAGE_3_FREE_PRODUCTION
            ) {
                val speechText = if (currentItem.hasExampleSentence) {
                    currentItem.exampleSentence.spanish
                } else {
                    currentItem.displaySpanish
                }
                tts.speak(speechText)
            }
            runCatching { screenFocusRequester.requestFocus() }
        } else if (!isRevealed && currentItem != null) {
            runCatching { inputFocusRequester.requestFocus() }
        }
    }

    fun playCurrentAudio() {
        val item = currentItem ?: return
        val textToSpeak = when {
            isRevealed && item.hasExampleSentence && (currentStage == ReviewStage.STAGE_2_CONTEXTUAL_CLOZE ||
                currentStage == ReviewStage.STAGE_3_FREE_PRODUCTION) -> item.exampleSentence.spanish
            currentStage == ReviewStage.STAGE_1_ARTICLE_RECOGNITION -> item.displaySpanish
            item.hasExampleSentence -> item.exampleSentence.spanish
            else -> item.displaySpanish
        }
        tts.speak(textToSpeak)
    }

    fun resetCardInputs() {
        selectedArticle = null
        typedInput = ""
        gradeResult = null
    }

    fun submitAnswer(revealAsDontKnow: Boolean = false) {
        val item = currentItem ?: return
        if (gradeResult != null) return

        val effectiveTyped = if (revealAsDontKnow) "" else typedInput
        val result = when (currentStage) {
            ReviewStage.STAGE_1_ARTICLE_RECOGNITION ->
                SpanishAnswerGrader.gradeStage1(item, selectedArticle, effectiveTyped)
            ReviewStage.STAGE_2_CONTEXTUAL_CLOZE ->
                SpanishAnswerGrader.gradeStage2Cloze(item, effectiveTyped)
            ReviewStage.STAGE_3_FREE_PRODUCTION ->
                SpanishAnswerGrader.gradeStage3Production(item, effectiveTyped)
        }
        gradeResult = result
        if (result.isPartialArticleLapse) {
            articleLapseCount++
        }
    }

    fun applyRating(rating: SrsRating) {
        val entry = currentEntry ?: return
        val result = gradeResult ?: return
        if (isSubmittingRating) return

        // Partial article lapse enforces Again or Hard (never Good/Easy)
        if (result.isPartialArticleLapse && (rating == SrsRating.GOOD || rating == SrsRating.EASY)) {
            return
        }

        isSubmittingRating = true
        scope.launch {
            val (updatedItem, scheduleResult) = repository.recordReview(
                item = entry.item,
                rating = rating,
                articleLapse = result.isPartialArticleLapse,
            )

            if (!entry.isRequeued && result.isCorrect && rating != SrsRating.AGAIN) {
                correctFirstTry++
            }

            if (scheduleResult.requeueInSession) {
                SessionQueueBuilder.requeueInSession(
                    queue = queue,
                    currentIndex = index,
                    item = ReviewQueueEntry(
                        uid = "${updatedItem.id}-retry-${System.nanoTime()}",
                        item = updatedItem,
                        isRequeued = true,
                    ),
                    offset = 3,
                )
            }

            // Record latest state in summary list (deduplicated by item id)
            val summaryEntry = ReviewedSummaryEntry(
                item = updatedItem,
                outcomeLabel = when {
                    result.isPartialArticleLapse -> "Article lapse (${rating.label})"
                    else -> rating.label
                },
                nextIntervalLabel = scheduleResult.intervalLabel,
                wasCorrect = result.isCorrect && rating != SrsRating.AGAIN,
            )
            val existingIdx = reviewedSummaries.indexOfFirst { it.item.id == updatedItem.id }
            if (existingIdx >= 0) {
                reviewedSummaries[existingIdx] = summaryEntry
            } else {
                reviewedSummaries.add(summaryEntry)
            }

            index++
            resetCardInputs()
            isSubmittingRating = false
        }
    }

    fun fastTrackCurrentCognate() {
        val entry = currentEntry ?: return
        if (!entry.item.isCognate || isSubmittingRating) return
        isSubmittingRating = true
        scope.launch {
            val (updatedItem, scheduleResult) = repository.fastTrackCognate(entry.item)
            if (!entry.isRequeued) {
                correctFirstTry++
            }
            fastTrackedCount++

            val summaryEntry = ReviewedSummaryEntry(
                item = updatedItem,
                outcomeLabel = "Known Cognate \u2192 Stage 2",
                nextIntervalLabel = scheduleResult.intervalLabel,
                wasCorrect = true,
                wasFastTracked = true,
            )
            val existingIdx = reviewedSummaries.indexOfFirst { it.item.id == updatedItem.id }
            if (existingIdx >= 0) {
                reviewedSummaries[existingIdx] = summaryEntry
            } else {
                reviewedSummaries.add(summaryEntry)
            }

            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(
                "Fast-tracked ${updatedItem.displaySpanish} \u2192 Stage 2 (${scheduleResult.intervalLabel})",
                duration = SnackbarDuration.Short,
            )

            index++
            resetCardInputs()
            isSubmittingRating = false
        }
    }

    val isFinished = loaded && queue.isNotEmpty() && index >= queue.size
    LaunchedEffect(isFinished) {
        if (isFinished && !sessionLogged && originalCount > 0) {
            sessionLogged = true
            val durationSec = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(1L)
            repository.logCompletedSession(
                correctCount = correctFirstTry,
                totalCount = originalCount,
                durationSeconds = durationSec,
            )
        }
    }

    AppScaffold(
        title = if (practiceAhead) "Practice Ahead" else "Spanish SRS Review",
        onBack = onBack,
        snackbarHostState = snackbar,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .focusRequester(screenFocusRequester)
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown || currentItem == null || isFinished) {
                        return@onPreviewKeyEvent false
                    }
                    when (keyEvent.key) {
                        Key.Enter, Key.NumPadEnter -> {
                            if (!isRevealed) {
                                submitAnswer(revealAsDontKnow = typedInput.isBlank() && selectedArticle == null)
                                true
                            } else {
                                val suggested = gradeResult?.suggestedRating ?: SrsRating.GOOD
                                applyRating(suggested)
                                true
                            }
                        }
                        Key.One, Key.NumPad1 -> if (isRevealed) {
                            applyRating(SrsRating.AGAIN); true
                        } else false
                        Key.Two, Key.NumPad2 -> if (isRevealed) {
                            applyRating(SrsRating.HARD); true
                        } else false
                        Key.Three, Key.NumPad3 -> if (isRevealed && gradeResult?.isPartialArticleLapse != true) {
                            applyRating(SrsRating.GOOD); true
                        } else false
                        Key.Four, Key.NumPad4 -> if (isRevealed && gradeResult?.isPartialArticleLapse != true) {
                            applyRating(SrsRating.EASY); true
                        } else false
                        Key.R -> {
                            if (isRevealed || keyEvent.isAltPressed || keyEvent.isCtrlPressed) {
                                playCurrentAudio()
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                },
        ) {
            when {
                !loaded -> LoadingBox()
                queue.isEmpty() -> EmptyMessage(
                    title = "No cards in deck",
                    body = "Return to the Spanish SRS deck to reload the starter vocabulary.",
                    actionLabel = "Back to deck",
                    onAction = onBack,
                )
                isFinished -> ReviewSummaryScreen(
                    reviewed = reviewedSummaries,
                    correctFirstTry = correctFirstTry,
                    totalOriginal = originalCount,
                    fastTrackedCount = fastTrackedCount,
                    articleLapseCount = articleLapseCount,
                    onSpeak = { tts.speak(it.displaySpanish) },
                    onDone = onBack,
                )
                currentEntry != null && currentItem != null -> {
                    val intervals = remember(currentEntry.uid, gradeResult) {
                        FsrsScheduler.previewIntervals(
                            item = currentItem,
                            now = Instant.now(),
                            articleLapse = gradeResult?.isPartialArticleLapse == true,
                        )
                    }
                    val progress = (index.toFloat() / queue.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StageBadge(stage = currentStage)
                                if (currentEntry.isRequeued) {
                                    RuleBreakerBadge(label = "Re-queued")
                                }
                            }
                            Text(
                                text = "${index + 1} / ${queue.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Prompt card tailored to Stage 1 / Stage 2 / Stage 3
                        when (currentStage) {
                            ReviewStage.STAGE_1_ARTICLE_RECOGNITION -> Stage1PromptCard(
                                item = currentItem,
                                isRevealed = isRevealed,
                                onPlayAudio = { playCurrentAudio() },
                                onFastTrackCognate = { fastTrackCurrentCognate() },
                            )
                            ReviewStage.STAGE_2_CONTEXTUAL_CLOZE -> Stage2ClozePromptCard(
                                item = currentItem,
                                entryUid = currentEntry.uid,
                                isRevealed = isRevealed,
                                onPlayAudio = { playCurrentAudio() },
                            )
                            ReviewStage.STAGE_3_FREE_PRODUCTION -> Stage3ProductionPromptCard(
                                item = currentItem,
                                entryUid = currentEntry.uid,
                                isRevealed = isRevealed,
                                onPlayAudio = { playCurrentAudio() },
                            )
                        }

                        // Interactive input area (hidden or locked once revealed)
                        if (!isRevealed) {
                            if (currentStage == ReviewStage.STAGE_1_ARTICLE_RECOGNITION &&
                                currentItem.pos == PartOfSpeech.NOUN
                            ) {
                                ArticleSelectorRow(
                                    selected = selectedArticle,
                                    onSelect = { selectedArticle = it },
                                )
                            }

                            OutlinedTextField(
                                value = typedInput,
                                onValueChange = { next ->
                                    typedInput = next
                                    // If user types "el " or "la " directly in Stage 1, sync the chip smoothly
                                    if (currentStage == ReviewStage.STAGE_1_ARTICLE_RECOGNITION) {
                                        val firstWord = next.trimStart().substringBefore(' ')
                                        if (next.contains(' ')) {
                                            SpanishArticle.fromText(firstWord)?.let { detected ->
                                                selectedArticle = detected
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(inputFocusRequester),
                                singleLine = true,
                                label = {
                                    Text(
                                        when (currentStage) {
                                            ReviewStage.STAGE_1_ARTICLE_RECOGNITION ->
                                                if (currentItem.pos != PartOfSpeech.NOUN) {
                                                    "Type the Spanish answer"
                                                } else if (selectedArticle != null) {
                                                    "Type noun (with '${selectedArticle!!.text}' selected) or full '${currentItem.article?.text ?: "el"} ...'"
                                                } else {
                                                    "Select article above & type noun (e.g. el problema)"
                                                }
                                            ReviewStage.STAGE_2_CONTEXTUAL_CLOZE ->
                                                if (currentItem.hasExampleSentence) {
                                                    "Fill the blank (include article)"
                                                } else if (currentItem.pos == PartOfSpeech.NOUN) {
                                                    "Type article + noun in Spanish"
                                                } else {
                                                    "Type the Spanish phrase"
                                                }
                                            ReviewStage.STAGE_3_FREE_PRODUCTION ->
                                                if (currentItem.hasExampleSentence) {
                                                    "Type the full Spanish sentence"
                                                } else if (currentItem.pos == PartOfSpeech.NOUN) {
                                                    "Produce article + noun from memory"
                                                } else {
                                                    "Produce the Spanish phrase from memory"
                                                }
                                        },
                                    )
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        submitAnswer(revealAsDontKnow = typedInput.isBlank() && selectedArticle == null)
                                    },
                                ),
                                shape = RoundedCornerShape(14.dp),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { submitAnswer(revealAsDontKnow = true) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Reveal")
                                }
                                Button(
                                    onClick = { submitAnswer(revealAsDontKnow = false) },
                                    enabled = typedInput.isNotBlank(),
                                    modifier = Modifier.weight(1.4f),
                                ) {
                                    Text("Check [Enter]")
                                }
                            }
                        } else {
                            // Reveal + Feedback + Gender Hint + SRS Rating buttons
                            val result = gradeResult!!
                            RevealFeedbackPanel(
                                item = currentItem,
                                entryUid = currentEntry.uid,
                                result = result,
                                userInputDisplay = buildUserInputDisplay(currentStage, selectedArticle, typedInput),
                                onPlaySentence = { tts.speak(currentItem.exampleSentence.spanish) },
                                onPlayWord = { tts.speak(currentItem.displaySpanish) },
                            )

                            SrsRatingBar(
                                intervals = intervals,
                                suggestedRating = result.suggestedRating,
                                restrictToLapseRatings = result.isPartialArticleLapse,
                                enabled = !isSubmittingRating,
                                onRate = { applyRating(it) },
                            )
                        }

                        KeyboardShortcutLegend(isRevealed = isRevealed)
                    }
                }
            }
        }
    }
}

private fun buildUserInputDisplay(
    stage: ReviewStage,
    selectedArticle: SpanishArticle?,
    typedInput: String,
): String {
    val trimmed = typedInput.trim()
    if (trimmed.isBlank()) return "(Revealed)"
    if (stage != ReviewStage.STAGE_1_ARTICLE_RECOGNITION || selectedArticle == null) return trimmed
    val firstWord = trimmed.substringBefore(' ')
    return if (SpanishArticle.fromText(firstWord) != null && trimmed.contains(' ')) {
        trimmed
    } else {
        "${selectedArticle.text} $trimmed"
    }
}

@Composable
private fun Stage1PromptCard(
    item: VocabItem,
    isRevealed: Boolean,
    onPlayAudio: () -> Unit,
    onFastTrackCognate: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (item.pos == PartOfSpeech.NOUN) {
                        "GERMAN \u2192 SPANISH (ARTICLE + NOUN)"
                    } else {
                        "GERMAN \u2192 SPANISH"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = item.unitLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = item.germanTranslation,
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = FontFamily.Serif,
            )

            if (!item.englishTranslation.isNullOrBlank()) {
                Text(
                    text = "EN: ${item.englishTranslation}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPlayAudio,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Listen in Spanish",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Spanish Audio [R]")
                }

                if (item.isCognate && !isRevealed) {
                    val cognateTint = GenderColors.cognateTint()
                    OutlinedButton(
                        onClick = onFastTrackCognate,
                        border = BorderStroke(1.dp, cognateTint.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = cognateTint.container,
                            contentColor = cognateTint.content,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Known Cognate (\u2192 S2, 5d)", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun Stage2ClozePromptCard(
    item: VocabItem,
    entryUid: String,
    isRevealed: Boolean,
    onPlayAudio: () -> Unit,
) {
    val parts = remember(item.id) {
        SpanishAnswerGrader.buildClozeParts(item.exampleSentence.spanish, item.exampleSentence.clozeTarget)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (item.hasExampleSentence) "COMPLETE THE CONTEXTUAL CLOZE" else "ACTIVE RECALL (TYPED)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = item.unitLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (item.hasExampleSentence) {
                val primaryColor = MaterialTheme.colorScheme.primary
                val secondaryColor = MaterialTheme.colorScheme.secondary
                Text(
                    text = buildAnnotatedString {
                        append(parts.beforeBlank)
                        withStyle(
                            SpanStyle(
                                color = if (isRevealed) secondaryColor else primaryColor,
                                fontWeight = FontWeight.Bold,
                            ),
                        ) {
                            append(if (isRevealed) parts.target else "[ _____ ]")
                        }
                        append(parts.afterBlank)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Serif,
                )

                Text(
                    text = item.exampleSentence.german,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                SentenceWordBreakdown(
                    glosses = item.exampleSentence.wordGlosses,
                    promptLanguage = GlossPromptLanguage.SPANISH_TO_GERMAN,
                    isRevealed = isRevealed,
                    resetKey = entryUid,
                )
            } else {
                Text(
                    text = item.germanTranslation,
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Serif,
                )
                if (!item.contextNotes.isNullOrBlank()) {
                    Text(
                        text = "Hint: ${item.contextNotes}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isRevealed) {
                OutlinedButton(
                    onClick = onPlayAudio,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (item.hasExampleSentence) "Replay Sentence [R]" else "Replay Spanish [R]")
                }
            }
        }
    }
}

@Composable
private fun Stage3ProductionPromptCard(
    item: VocabItem,
    entryUid: String,
    isRevealed: Boolean,
    onPlayAudio: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "FREE PRODUCTION \u2014 TRANSLATE INTO SPANISH",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = item.unitLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (item.hasExampleSentence) {
                Text(
                    text = item.exampleSentence.german,
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Serif,
                )

                Text(
                    text = "Target concept: ${item.germanTranslation} (include article & agreement)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                SentenceWordBreakdown(
                    glosses = item.exampleSentence.wordGlosses,
                    promptLanguage = GlossPromptLanguage.GERMAN_TO_SPANISH,
                    isRevealed = isRevealed,
                    resetKey = entryUid,
                )
            } else {
                Text(
                    text = item.germanTranslation,
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Serif,
                )
                Text(
                    text = if (item.pos == PartOfSpeech.NOUN) {
                        "Produce the Spanish noun with its article from memory"
                    } else {
                        "Produce the Spanish expression from memory"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (isRevealed) {
                OutlinedButton(
                    onClick = onPlayAudio,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (item.hasExampleSentence) "Replay Sentence [R]" else "Replay Spanish [R]")
                }
            }
        }
    }
}

@Composable
private fun ArticleSelectorRow(
    selected: SpanishArticle?,
    onSelect: (SpanishArticle) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Choose article (required for every noun):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpanishArticle.entries.forEach { article ->
                val isSelected = selected == article
                val tint = GenderColors.articleTint(article)
                OutlinedButton(
                    onClick = { onSelect(article) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) tint.border else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isSelected) tint.container else MaterialTheme.colorScheme.surface,
                        contentColor = if (isSelected) tint.content else MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    Text(
                        text = article.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun RevealFeedbackPanel(
    item: VocabItem,
    entryUid: String,
    result: GradeResult,
    userInputDisplay: String,
    onPlaySentence: () -> Unit,
    onPlayWord: () -> Unit,
) {
    val accentWarnTint = GenderColors.accentWarningTint()
    val ruleTint = GenderColors.ruleBreakerTint()

    val (bannerBg, bannerFg, bannerBorder, bannerIcon, bannerHeadline) = when (result.status) {
        GradeStatus.EXACT -> Tuple5(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
            Icons.Filled.CheckCircle,
            "Correct!",
        )
        GradeStatus.CORRECT_WITH_ACCENT_WARNING -> Tuple5(
            accentWarnTint.container,
            accentWarnTint.content,
            accentWarnTint.border,
            Icons.Filled.WarningAmber,
            result.accentWarning ?: "Correct! Watch the accent.",
        )
        GradeStatus.ARTICLE_LAPSE -> Tuple5(
            ruleTint.container,
            ruleTint.content,
            ruleTint.border,
            Icons.Filled.WarningAmber,
            "Article lapse \u2014 re-queued this session",
        )
        GradeStatus.INCORRECT -> Tuple5(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
            Icons.Filled.ErrorOutline,
            result.meaningChangingAccentError ?: "Not quite \u2014 review the answer below",
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bannerBg,
        border = BorderStroke(1.dp, bannerBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(bannerIcon, contentDescription = null, tint = bannerFg, modifier = Modifier.size(20.dp))
                Text(
                    text = bannerHeadline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = bannerFg,
                )
            }
            if (!result.articleFeedback.isNullOrBlank()) {
                Text(
                    text = result.articleFeedback,
                    style = MaterialTheme.typography.bodyMedium,
                    color = bannerFg,
                )
            }
            if (result.status != GradeStatus.EXACT) {
                Text(
                    text = "Your answer: $userInputDisplay",
                    style = MaterialTheme.typography.bodySmall,
                    color = bannerFg.copy(alpha = 0.85f),
                )
            }
        }
    }

    // Highlighted Gender Rule Hint card (prominently emphasized on article lapses or irregular nouns)
    if (!item.genderRuleHint.isNullOrBlank()) {
        val emphasize = result.isPartialArticleLapse || item.isIrregularGender
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (emphasize) ruleTint.container else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(
                width = if (emphasize) 1.5.dp else 1.dp,
                color = if (emphasize) ruleTint.border else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = if (emphasize) ruleTint.content else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Column {
                    Text(
                        text = if (result.isPartialArticleLapse) "GENDER RULE HINT (KEY FIX)" else "GENDER RULE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (emphasize) ruleTint.content else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = item.genderRuleHint,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (emphasize) ruleTint.content else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    // Canonical Answer Card — always bundles article + lemma via SpanishVocabTerm
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpanishVocabTerm(
                    item = item,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = onPlayWord,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen", modifier = Modifier.size(16.dp))
                }
            }

            Text(
                text = buildString {
                    append(item.germanTranslation)
                    if (!item.englishTranslation.isNullOrBlank()) {
                        append(" \u00b7 ")
                        append(item.englishTranslation)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!item.contextNotes.isNullOrBlank()) {
                Text(
                    text = item.contextNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (item.hasExampleSentence) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = item.exampleSentence.spanish,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = item.exampleSentence.german,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onPlaySentence,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen to sentence", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("R", style = MaterialTheme.typography.labelSmall)
                    }
                }

                SentenceWordBreakdown(
                    glosses = item.exampleSentence.wordGlosses,
                    promptLanguage = GlossPromptLanguage.SPANISH_TO_GERMAN,
                    isRevealed = true,
                    resetKey = "$entryUid-reveal",
                )
            }
        }
    }
}

@Composable
private fun SrsRatingBar(
    intervals: Map<SrsRating, String>,
    suggestedRating: SrsRating,
    restrictToLapseRatings: Boolean,
    enabled: Boolean,
    onRate: (SrsRating) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = if (restrictToLapseRatings) {
                "Article lapse: rate Again (1) or Hard (2) \u2014 card will re-appear this session"
            } else {
                "Rate recall (keys 1\u20134):"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SrsRating.entries.forEach { rating ->
                val allowed = !restrictToLapseRatings || rating == SrsRating.AGAIN || rating == SrsRating.HARD
                val isSuggested = rating == suggestedRating && allowed
                val containerColor = when {
                    !allowed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    rating == SrsRating.AGAIN -> MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isSuggested) 1f else 0.7f)
                    rating == SrsRating.HARD -> GenderColors.accentWarningTint().container
                    rating == SrsRating.GOOD -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isSuggested) 1f else 0.75f)
                    else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isSuggested) 1f else 0.75f)
                }
                val contentColor = when {
                    !allowed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    rating == SrsRating.AGAIN -> MaterialTheme.colorScheme.onErrorContainer
                    rating == SrsRating.HARD -> GenderColors.accentWarningTint().content
                    rating == SrsRating.GOOD -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onTertiaryContainer
                }
                OutlinedButton(
                    onClick = { onRate(rating) },
                    enabled = enabled && allowed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (isSuggested) 2.dp else 1.dp,
                        color = if (isSuggested) contentColor else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = containerColor,
                        contentColor = contentColor,
                    ),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${rating.shortcut} \u00b7 ${rating.label}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = intervals[rating].orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyboardShortcutLegend(isRevealed: Boolean) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = if (isRevealed) "Enter: accept suggested rating" else "Enter: check / reveal",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "1\u20134: Again / Hard / Good / Easy",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "R: replay Spanish TTS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReviewSummaryScreen(
    reviewed: List<ReviewedSummaryEntry>,
    correctFirstTry: Int,
    totalOriginal: Int,
    fastTrackedCount: Int,
    articleLapseCount: Int,
    onSpeak: (VocabItem) -> Unit,
    onDone: () -> Unit,
) {
    val pct = if (totalOriginal > 0) (correctFirstTry * 100) / totalOriginal else 100
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Session Complete", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
                Text(
                    text = "$pct% first-try recall \u00b7 $correctFirstTry of $totalOriginal cards",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = "Cognates fast-tracked: $fastTrackedCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Article lapses caught: $articleLapseCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            text = "Reviewed Vocabulary",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )

        reviewed.forEach { entry ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Never render bare nouns in post-review summary!
                        SpanishVocabTerm(
                            item = entry.item,
                            textStyle = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = { onSpeak(entry.item) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen", modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = entry.item.germanTranslation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StageBadge(stage = entry.item.reviewStage)
                        Text(
                            text = "${entry.outcomeLabel} \u00b7 next ${entry.nextIntervalLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.wasCorrect) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text("Back to Spanish SRS Deck")
        }
    }
}

private data class Tuple5<A, B, C, D, E>(
    val a: A,
    val b: B,
    val c: C,
    val d: D,
    val e: E,
)
