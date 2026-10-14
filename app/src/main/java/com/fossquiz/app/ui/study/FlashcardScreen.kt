package com.fossquiz.app.ui.study

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.FlashcardProgress
import com.fossquiz.app.data.FlashcardProgressManager
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
                setId = setId,
                cards = vm.cards,
                languageAName = vm.languageAName,
                languageBName = vm.languageBName,
                onToggleStar = vm::toggleStar,
                onLogSession = { mode, correct, total ->
                    vm.logStudySession(mode, correct, total)
                },
                onBack = onBack,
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
    setId: String,
    cards: List<CardEntity>,
    languageAName: String,
    languageBName: String,
    onToggleStar: (CardEntity) -> Unit,
    onLogSession: (mode: String, correct: Int, total: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initialIds = remember(cards) { cards.map { it.id } }

    var order by remember(initialIds) { mutableStateOf(initialIds) }
    var index by remember(order) { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    var correctIds by remember(order) { mutableStateOf(setOf<String>()) }
    var incorrectIds by remember(order) { mutableStateOf(setOf<String>()) }
    var isFinished by remember(order) { mutableStateOf(false) }
    var resumedFromSave by remember { mutableStateOf(false) }

    // Swipe gesture offset state
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX = remember { Animatable(0f) }

    // Auto-resume from previous session
    LaunchedEffect(setId, initialIds) {
        val saved = FlashcardProgressManager.loadProgress(context, setId, initialIds)
        if (saved != null) {
            order = saved.order
            index = saved.index
            flipped = saved.flipped
            correctIds = saved.correctIds
            incorrectIds = saved.incorrectIds
            resumedFromSave = true
        }
    }

    val safeIndex = index.coerceIn(0, (order.size - 1).coerceAtLeast(0))
    val currentCardId = order.getOrNull(safeIndex)
    val card = cards.firstOrNull { it.id == currentCardId }

    // Auto-save whenever index, flip state, or scoring changes
    LaunchedEffect(safeIndex, flipped, correctIds, incorrectIds, order, isFinished) {
        if (!isFinished && order.isNotEmpty()) {
            FlashcardProgressManager.saveProgress(
                context,
                FlashcardProgress(
                    setId = setId,
                    index = safeIndex,
                    order = order,
                    flipped = flipped,
                    correctIds = correctIds,
                    incorrectIds = incorrectIds,
                ),
            )
        }
    }

    val rotation by animateFloatAsState(if (flipped) 180f else 0f, label = "flip")
    val density = LocalDensity.current.density

    if (isFinished) {
        LaunchedEffect(Unit) {
            FlashcardProgressManager.clearProgress(context, setId)
        }

        val total = order.size
        val correctCount = correctIds.size
        val incorrectCards = cards.filter { it.id in incorrectIds }
        val scorePercent = if (total > 0) (correctCount * 100) / total else 0

        FlashcardFinished(
            correctCount = correctCount,
            totalCount = total,
            scorePercent = scorePercent,
            incorrectCards = incorrectCards,
            languageAName = languageAName,
            languageBName = languageBName,
            onRestartAll = {
                order = initialIds
                index = 0
                flipped = false
                correctIds = emptySet()
                incorrectIds = emptySet()
                isFinished = false
                resumedFromSave = false
                FlashcardProgressManager.clearProgress(context, setId)
            },
            onRestartMissed = {
                if (incorrectIds.isNotEmpty()) {
                    order = incorrectIds.toList().shuffled()
                    index = 0
                    flipped = false
                    correctIds = emptySet()
                    incorrectIds = emptySet()
                    isFinished = false
                    resumedFromSave = false
                    FlashcardProgressManager.clearProgress(context, setId)
                }
            },
            onBack = onBack,
            modifier = modifier,
        )
        return
    }

    val progress = ((safeIndex + 1).toFloat() / order.size.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )

        // Resumed session indicator banner
        if (resumedFromSave) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Resumed session (card ${safeIndex + 1} of ${order.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    TextButton(
                        onClick = {
                            FlashcardProgressManager.clearProgress(context, setId)
                            order = initialIds
                            index = 0
                            flipped = false
                            correctIds = emptySet()
                            incorrectIds = emptySet()
                            resumedFromSave = false
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text("Start over", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Card ${safeIndex + 1} of ${order.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    Icons.Filled.Swipe,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (correctIds.isNotEmpty()) {
                    Text(
                        "${correctIds.size} right",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (incorrectIds.isNotEmpty()) {
                    Text(
                        "${incorrectIds.size} wrong",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // SWIPEABLE CARD CONTAINER
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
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
                    .offset {
                        IntOffset(
                            x = (dragOffsetX + animatedOffsetX.value).roundToInt(),
                            y = 0,
                        )
                    }
                    .graphicsLayer {
                        rotationY = rotation
                        val dragTotal = dragOffsetX + animatedOffsetX.value
                        rotationZ = (dragTotal / 40f).coerceIn(-12f, 12f)
                        cameraDistance = 12f * density
                    }
                    .pointerInput(safeIndex, order.size) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val threshold = 80.dp.toPx()
                                if (dragOffsetX < -threshold && safeIndex < order.lastIndex) {
                                    // Swipe left -> next card
                                    scope.launch {
                                        animatedOffsetX.animateTo(-400f, spring())
                                        index = safeIndex + 1
                                        flipped = false
                                        dragOffsetX = 0f
                                        animatedOffsetX.snapTo(0f)
                                    }
                                } else if (dragOffsetX > threshold && safeIndex > 0) {
                                    // Swipe right -> previous card
                                    scope.launch {
                                        animatedOffsetX.animateTo(400f, spring())
                                        index = safeIndex - 1
                                        flipped = false
                                        dragOffsetX = 0f
                                        animatedOffsetX.snapTo(0f)
                                    }
                                } else {
                                    // Snap back
                                    scope.launch {
                                        dragOffsetX = 0f
                                        animatedOffsetX.animateTo(0f, spring())
                                    }
                                }
                            },
                            onDragCancel = {
                                dragOffsetX = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX += dragAmount
                            },
                        )
                    }
                    .clickable {
                        // Only flip if not currently dragging
                        if (kotlin.math.abs(dragOffsetX) < 10f) {
                            flipped = !flipped
                        }
                    },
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
                        if (flipped) "Tap to flip back • Swipe left/right to swap cards" else "Tap to flip • Swipe left/right to swap cards",
                        modifier = Modifier.padding(top = 18.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (showFront) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            Color(0xFFD5E4DE)
                        },
                    )
                }
            }
        }

        // Right / Wrong Scoring Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = {
                    if (card != null) {
                        val newIncorrect = incorrectIds + card.id
                        val newCorrect = correctIds - card.id
                        incorrectIds = newIncorrect
                        correctIds = newCorrect

                        if (safeIndex < order.lastIndex) {
                            index = safeIndex + 1
                            flipped = false
                        } else {
                            onLogSession("flashcards", newCorrect.size, order.size)
                            isFinished = true
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Got it wrong")
            }

            Button(
                onClick = {
                    if (card != null) {
                        val newCorrect = correctIds + card.id
                        val newIncorrect = incorrectIds - card.id
                        correctIds = newCorrect
                        incorrectIds = newIncorrect

                        if (safeIndex < order.lastIndex) {
                            index = safeIndex + 1
                            flipped = false
                        } else {
                            onLogSession("flashcards", newCorrect.size, order.size)
                            isFinished = true
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Got it right")
            }
        }

        // Auxiliary controls: Prev, Star, Shuffle, Next
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = {
                        if (safeIndex > 0) {
                            index = safeIndex - 1
                            flipped = false
                        }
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
                        if (safeIndex < order.lastIndex) {
                            index = safeIndex + 1
                            flipped = false
                        }
                    },
                    enabled = safeIndex < order.lastIndex,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next card")
                }
            }
        }
    }
}

@Composable
private fun FlashcardFinished(
    correctCount: Int,
    totalCount: Int,
    scorePercent: Int,
    incorrectCards: List<CardEntity>,
    languageAName: String,
    languageBName: String,
    onRestartAll: () -> Unit,
    onRestartMissed: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Deck Completed! 🎉",
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Serif,
                )
                Text(
                    "$scorePercent% score • $correctCount right, ${totalCount - correctCount} wrong of $totalCount cards",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (scorePercent >= 80) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (incorrectCards.isNotEmpty()) {
            item {
                Text(
                    "Cards to review (${incorrectCards.size}):",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(incorrectCards, key = { it.id }) { card ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    ),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(card.languageA, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(
                                card.languageB,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.End,
                            )
                        }
                        if (card.notes.isNotBlank()) {
                            Text(
                                card.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 12.dp)) {
                if (incorrectCards.isNotEmpty()) {
                    Button(
                        onClick = onRestartMissed,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Practice missed cards (${incorrectCards.size})")
                    }
                }
                Button(
                    onClick = onRestartAll,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Practice whole deck again")
                }
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Back to set")
                }
            }
        }
    }
}
