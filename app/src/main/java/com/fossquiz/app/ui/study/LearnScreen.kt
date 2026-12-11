package com.fossquiz.app.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import com.fossquiz.app.ui.normalizeAnswer
import java.util.UUID

@Composable
fun LearnRoute(
    repository: StudyRepository,
    source: StudySource,
    onBack: () -> Unit,
) {
    val vm = viewModel(key = "learn-${source.key}") { SessionViewModel(repository, source) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(vm.statusBanner) {
        val msg = vm.statusBanner ?: return@LaunchedEffect
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(msg, duration = SnackbarDuration.Short)
        vm.clearStatusBanner()
    }

    AppScaffold(
        title = vm.title.ifBlank { "Learn" },
        onBack = onBack,
        snackbarHostState = snackbar,
    ) { padding ->
        when {
            !vm.ready -> LoadingBox(Modifier.padding(padding))
            vm.missing || vm.cards.isEmpty() -> EmptyMessage(
                title = if (vm.isDifficultMode) "No difficult words" else "Nothing to learn",
                body = if (vm.isDifficultMode) {
                    "You have mastered all difficult words in this list!"
                } else {
                    "This set needs at least one complete card."
                },
                modifier = Modifier.padding(padding),
                actionLabel = "Back",
                onAction = onBack,
            )
            else -> {
                val cardById = remember(vm.cards) { vm.cards.associateBy { it.id } }
                val signature = vm.cards.joinToString {
                    "${it.id}|${it.languageA}|${it.languageB}|${it.notes}"
                }
                val questions = remember(signature, vm.languageAName, vm.languageBName, vm.cardLanguageNames) {
                    buildQuestions(vm.cards, vm.languageAName, vm.languageBName, vm.cardLanguageNames)
                }
                LearnSession(
                    questions = questions,
                    cardById = cardById,
                    setTitleFor = { card -> if (vm.hasMultipleSources) vm.setTitleFor(card) else null },
                    backLabel = if (vm.isSingleSet) "Back to set" else "Done",
                    onRecordCard = { card, correct -> vm.recordCardResult(card, correct) },
                    onSessionFinished = { correct, total, durationSec ->
                        vm.logStudySession("learn", correct, total, durationSeconds = durationSec)
                    },
                    modifier = Modifier.padding(padding),
                    onBack = onBack,
                )
            }
        }
    }
}

@Composable
private fun LearnSession(
    questions: List<Question>,
    cardById: Map<String, CardEntity>,
    setTitleFor: (CardEntity?) -> String?,
    backLabel: String,
    onRecordCard: (CardEntity, Boolean) -> Unit,
    onSessionFinished: (correct: Int, total: Int, durationSec: Long) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    val queue = remember(questions) { mutableStateListOf(*questions.toTypedArray()) }
    var index by remember(questions) { mutableIntStateOf(0) }
    var picked by remember(questions) { mutableStateOf<String?>(null) }
    var written by remember(questions) { mutableStateOf("") }
    var resolved by remember(questions) { mutableStateOf(false) }
    var firstTry by remember(questions) { mutableIntStateOf(0) }
    var loggedRound by remember(questions) { mutableStateOf(false) }
    var startedAt by remember(questions) { mutableLongStateOf(System.currentTimeMillis()) }
    val original = questions.size

    if (index >= queue.size) {
        LaunchedEffect(loggedRound) {
            if (!loggedRound && original > 0) {
                loggedRound = true
                val durationSec = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
                onSessionFinished(firstTry, original, durationSec)
            }
        }
        Finished(
            correct = firstTry,
            total = original,
            backLabel = backLabel,
            modifier = modifier,
            onAgain = {
                queue.clear()
                queue.addAll(questions.map { resetAttempt(it) }.shuffled())
                index = 0
                picked = null
                written = ""
                resolved = false
                firstTry = 0
                loggedRound = false
                startedAt = System.currentTimeMillis()
            },
            onDone = onBack,
        )
        return
    }

    val question = queue[index]
    val card = cardById[question.cardId]
    val sourceSetTitle = setTitleFor(card)
    val progress = ((index.toFloat()) / original.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
    val currentlyCorrect = when (question) {
        is Question.Choice -> picked == question.answer
        is Question.Written -> written.isNotBlank() && normalizeAnswer(written) == normalizeAnswer(question.answer)
    }
    val willRequeue = resolved && !currentlyCorrect && question.attempt == 0
    val isLast = index >= queue.lastIndex && !willRequeue

    fun submitWritten(skipAsWrong: Boolean = false) {
        if (resolved) return
        if (skipAsWrong) written = ""
        resolved = true
        val correct = !skipAsWrong && written.isNotBlank() &&
            normalizeAnswer(written) == normalizeAnswer(question.answer)
        if (question.attempt == 0) {
            if (correct) firstTry++
            card?.let { onRecordCard(it, correct) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (index >= original) "Reviewing a miss" else "Question ${index + 1} of $original",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (sourceSetTitle != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = sourceSetTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Text(question.promptLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(question.prompt, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif)
        when (question) {
            is Question.Choice -> {
                question.options.forEach { option ->
                    val selected = picked == option
                    val correct = resolved && option == question.answer
                    val wrong = resolved && selected && option != question.answer
                    OutlinedButton(
                        onClick = {
                            if (resolved) return@OutlinedButton
                            picked = option
                            resolved = true
                            val isRight = option == question.answer
                            if (question.attempt == 0) {
                                if (isRight) firstTry++
                                card?.let { onRecordCard(it, isRight) }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(
                            1.dp,
                            when {
                                correct -> MaterialTheme.colorScheme.secondary
                                wrong -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            },
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = when {
                                correct -> MaterialTheme.colorScheme.secondaryContainer
                                wrong -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surface
                            },
                            contentColor = when {
                                correct -> MaterialTheme.colorScheme.onSecondaryContainer
                                wrong -> MaterialTheme.colorScheme.onErrorContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        ),
                    ) {
                        Text(option, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
                    }
                }
                if (resolved && picked != question.answer) {
                    Text(
                        "The card says: ${question.answer}",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (resolved && question.notes.isNotBlank()) {
                    Text(
                        question.notes,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            is Question.Written -> {
                OutlinedTextField(
                    value = written,
                    onValueChange = { if (!resolved) written = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Your answer") },
                    singleLine = true,
                    enabled = !resolved,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (written.isNotBlank()) submitWritten(skipAsWrong = false)
                        },
                    ),
                )
                if (!resolved) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { submitWritten(skipAsWrong = true) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Don't know") }
                        Button(
                            onClick = { submitWritten(skipAsWrong = false) },
                            enabled = written.isNotBlank(),
                            modifier = Modifier.weight(1f),
                        ) { Text("Check") }
                    }
                } else {
                    Text(
                        if (currentlyCorrect) "Matched!" else "The card says: ${question.answer}",
                        color = if (currentlyCorrect) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    if (question.notes.isNotBlank()) {
                        Text(
                            question.notes,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (resolved) {
            Button(
                onClick = {
                    if (willRequeue) queue.add(retry(question))
                    index++
                    picked = null
                    written = ""
                    resolved = false
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (isLast) "See results" else "Continue") }
        }
    }
}

@Composable
private fun Finished(
    correct: Int,
    total: Int,
    backLabel: String,
    modifier: Modifier,
    onAgain: () -> Unit,
    onDone: () -> Unit,
) {
    val pct = if (total > 0) (correct * 100) / total else 0
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text("Round done", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
        Text(
            "$pct% \u2022 $correct of $total right on the first try.",
            style = MaterialTheme.typography.titleMedium,
            color = if (pct >= 80) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
        )
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Practice again") }
        OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(backLabel) }
    }
}

private fun retry(question: Question): Question = when (question) {
    is Question.Choice -> question.copy(uid = UUID.randomUUID().toString(), attempt = 1)
    is Question.Written -> question.copy(uid = UUID.randomUUID().toString(), attempt = 1)
}

private fun resetAttempt(question: Question): Question = when (question) {
    is Question.Choice -> question.copy(uid = UUID.randomUUID().toString(), attempt = 0)
    is Question.Written -> question.copy(uid = UUID.randomUUID().toString(), attempt = 0)
}
