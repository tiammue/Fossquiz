package com.fossquiz.app.ui.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import com.fossquiz.app.ui.normalizeAnswer

@Composable
fun TestRoute(
    repository: StudyRepository,
    setId: String,
    onBack: () -> Unit,
) {
    val vm = viewModel(key = "test-$setId") { SessionViewModel(repository, setId) }
    AppScaffold(title = vm.title.ifBlank { "Test" }, onBack = onBack) { padding ->
        when {
            !vm.ready -> LoadingBox(Modifier.padding(padding))
            vm.missing || vm.cards.isEmpty() -> EmptyMessage(
                title = "Nothing to test",
                body = "Add a complete card to this set first.",
                modifier = Modifier.padding(padding),
                actionLabel = "Back",
                onAction = onBack,
            )
            else -> TestSession(
                cards = vm.cards,
                languageAName = vm.languageAName,
                languageBName = vm.languageBName,
                modifier = Modifier.padding(padding),
                onBack = onBack,
            )
        }
    }
}

@Composable
private fun TestSession(
    cards: List<CardEntity>,
    languageAName: String,
    languageBName: String,
    modifier: Modifier,
    onBack: () -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    val paper = remember(cards, attempt, languageAName, languageBName) {
        buildTestQuestions(cards, languageAName, languageBName)
    }
    var answers by remember(attempt) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var submitted by remember(attempt) { mutableStateOf(false) }

    if (submitted) {
        val graded = paper.map { question ->
            val given = answers[question.uid].orEmpty()
            question to (given.isNotBlank() && normalizeAnswer(given) == normalizeAnswer(question.answer))
        }
        val correct = graded.count { it.second }
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Score", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    "$correct / ${paper.size}",
                    style = MaterialTheme.typography.headlineLarge,
                    fontFamily = FontFamily.Serif,
                )
                Text(
                    "Written answers match the card, ignoring case and extra spaces.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(graded, key = { _, item -> item.first.uid }) { _, (question, ok) ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (ok) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(question.prompt, style = MaterialTheme.typography.titleMedium)
                        Text(if (ok) "Correct" else "Expected: ${question.answer}")
                        val given = answers[question.uid].orEmpty()
                        if (!ok && given.isNotBlank()) Text("You wrote: $given")
                        if (!ok && given.isBlank()) Text("Left blank")
                        if (question.notes.isNotBlank()) Text("Notes: ${question.notes}")
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        submitted = false
                        answers = emptyMap()
                        attempt++
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Try again") }
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text("Back to set")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Answer every question, then check the score.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        itemsIndexed(paper, key = { _, question -> question.uid }) { index, question ->
            QuestionBlock(
                index = index + 1,
                question = question,
                answer = answers[question.uid].orEmpty(),
                onAnswer = { value -> answers = answers + (question.uid to value) },
            )
        }
        item {
            Button(onClick = { submitted = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Check answers")
            }
        }
    }
}

@Composable
private fun QuestionBlock(
    index: Int,
    question: Question,
    answer: String,
    onAnswer: (String) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "$index. ${question.promptLabel}",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(question.prompt, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            when (question) {
                is Question.Written -> OutlinedTextField(
                    value = answer,
                    onValueChange = onAnswer,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Answer") },
                )
                is Question.Choice -> question.options.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAnswer(option) },
                    ) {
                        RadioButton(selected = answer == option, onClick = { onAnswer(option) })
                        Text(option, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
