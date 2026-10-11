package com.fossquiz.app.ui.study

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox

@Composable
fun FlashcardRoute(
    repository: StudyRepository,
    setId: String,
    onBack: () -> Unit,
) {
    val vm = viewModel(key = "flash-$setId") { SessionViewModel(repository, setId) }
    AppScaffold(title = vm.title.ifBlank { "Flashcards" }, onBack = onBack) { padding ->
        when {
            !vm.ready -> LoadingBox(Modifier.padding(padding))
            vm.missing -> EmptyMessage(
                title = "This set is gone",
                body = "It may have been deleted.",
                modifier = Modifier.padding(padding),
                actionLabel = "Back",
                onAction = onBack,
            )
            vm.cards.isEmpty() -> EmptyMessage(
                title = "Nothing to flip",
                body = "Add Language A and Language B on a card first.",
                modifier = Modifier.padding(padding),
            )
            else -> FlashDeck(
                cards = vm.cards,
                languageAName = vm.languageAName,
                languageBName = vm.languageBName,
                onToggleStar = vm::toggleStar,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp),
            )
        }
    }
}

@Composable
private fun FlashDeck(
    cards: List<CardEntity>,
    languageAName: String,
    languageBName: String,
    onToggleStar: (CardEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ids = cards.map { it.id }
    var order by remember(ids) { mutableStateOf(ids) }
    var index by remember(ids) { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    val safeIndex = index.coerceIn(0, (order.size - 1).coerceAtLeast(0))
    val card = cards.firstOrNull { it.id == order.getOrNull(safeIndex) }
    LaunchedEffect(card?.id) { flipped = false }
    val rotation by animateFloatAsState(if (flipped) 180f else 0f, label = "flip")
    val density = LocalDensity.current.density

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "${safeIndex + 1} / ${order.size}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .offset(y = 14.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {}
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .graphicsLayer {
                        rotationY = rotation
                        cameraDistance = 12f * density
                    }
                    .clickable { flipped = !flipped },
                shape = MaterialTheme.shapes.large,
                color = if (rotation <= 90f) MaterialTheme.colorScheme.surface else Color(0xFF1A3330),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            ) {
                val showFront = rotation <= 90f
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { if (!showFront) rotationY = 180f }
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (showFront) languageAName.uppercase() else languageBName.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (showFront) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(0xFFE7C7B4)
                        },
                    )
                    Text(
                        text = if (card == null) {
                            ""
                        } else if (showFront) {
                            card.languageA
                        } else {
                            card.languageB
                        },
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center,
                        color = if (showFront) MaterialTheme.colorScheme.onSurface else Color(0xFFF6F1E7),
                    )
                    if (!showFront && !card?.notes.isNullOrBlank()) {
                        Text(
                            text = card!!.notes,
                            modifier = Modifier.padding(top = 14.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = Color(0xFFD5E4DE),
                        )
                    }
                    Text(
                        "Tap to flip",
                        modifier = Modifier.padding(top = 18.dp),
                        color = if (showFront) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            Color(0xFFD5E4DE)
                        },
                    )
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = {
                        if (safeIndex > 0) index = safeIndex - 1
                    },
                    enabled = safeIndex > 0,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous card")
                }
                IconButton(onClick = { card?.let(onToggleStar) }, enabled = card != null) {
                    Icon(
                        imageVector = if (card?.starred == true) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (card?.starred == true) "Unstar" else "Star",
                        tint = if (card?.starred == true) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
                IconButton(onClick = {
                    order = order.shuffled()
                    index = 0
                    flipped = false
                }) {
                    Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle")
                }
                IconButton(
                    onClick = {
                        if (safeIndex < order.lastIndex) index = safeIndex + 1
                    },
                    enabled = safeIndex < order.lastIndex,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next card")
                }
            }
        }
        Button(
            onClick = {
                index = 0
                flipped = false
            },
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        ) {
            Text("Start over")
        }
    }
}
