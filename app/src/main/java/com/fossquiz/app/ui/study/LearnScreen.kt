package com.fossquiz.app.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import com.fossquiz.app.ui.normalizeAnswer
import java.util.UUID

@Composable
fun LearnRoute(
    repository: StudyRepository,
    setId: String,
    onBack: () -> Unit,
) {
    val vm = viewModel(key = "learn-$setId") { SessionViewModel(repository, setId) }
    AppScaffold(title = vm.title.ifBlank { "Learn" }, onBack = onBack) { padding ->
        when {
            !vm.ready -> LoadingBox(Modifier.padding(padding))
            vm.missing || vm.cards.isEmpty() -> EmptyMessage(
                title = "Nothing to learn",
                body = "This set needs at least one complete card.",
                modifier = Modifier.padding(padding),
                actionLabel = "Back",
                onAction = onBack,
            )
            else -> {
                val signature = vm.cards.joinToString {
                    "${it.id}|${it.languageA}|${it.languageB}|${it.notes}"
                }
                val questions = remember(signature, vm.languageAName, vm.languageBName) {
                    buildQuestions(vm.cards, vm.languageAName, vm.languageBName)
                }
                LearnSession(questions, Modifier.padding(padding), onBack)
            }
        }
    }
}

@Composable
private fun LearnSession(
    questions: List<Question>,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    val queue = remember(questions) { mutableStateListOf(*questions.toTypedArray()) }
    var index by remember(questions) { mutableIntStateOf(0) }
    var picked by remember(questions) { mutableStateOf<String?>(null) }
    var written by remember(questions) { mutableStateOf("") }
    var resolved by remember(questions) { mutableStateOf(false) }
    var firstTry by remember(questions) { mutableIntStateOf(0) }
    val original = questions.size

    if (index >= queue.size) {
        Finished(
            correct = firstTry,
            total = original,
            modifier = modifier,
            onAgain = {
                queue.clear()
                queue.addAll(questions.map { resetAttempt(it) }.shuffled())
                index = 0
                picked = null
                written = ""
                resolved = false
                firstTry = 0
            },
            onDone = onBack,
        )
        return
    }

    val question = queue[index]
    val progress = ((index.toFloat()) / original.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
    val currentlyCorrect = when (question) {
        is Question.Choice -> picked == question.answer
        is Question.Written -> normalizeAnswer(written) == normalizeAnswer(question.answer)
    }
    val willRequeue = resolved && !currentlyCorrect && question.attempt == 0
    val isLast = index >= queue.lastIndex && !willRequeue

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        Text(
            if (index >= original) "Reviewing a miss" else "Question ${index + 1} of $original",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
                            if (option == question.answer && question.attempt == 0) firstTry++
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
                            contentColor = MaterialTheme.colorScheme.onSurface,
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
                    minLines = 2,
                    enabled = !resolved,
                )
                if (!resolved) {
                    Button(
                        onClick = {
                            resolved = true
                            val correct = normalizeAnswer(written) == normalizeAnswer(question.answer)
                            if (correct && question.attempt == 0) firstTry++
                        },
                        enabled = written.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Check") }
                } else {
                    Text(
                        if (currentlyCorrect) "Matched." else "The card says: ${question.answer}",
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
    modifier: Modifier,
    onAgain: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text("Round done", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
        Text("$correct of $total right on the first try.")
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Practice again") }
        OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Back to set") }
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
