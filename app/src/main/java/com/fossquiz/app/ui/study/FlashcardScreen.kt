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
import androidx.compose.material.icons.filled.SwapHoriz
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
import com.fossquiz.app.data.StudyMistakesManager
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
    initialMissedOnly: Boolean = false,
    onBack: () -> Unit,
) {
    val vm = viewModel(key = "flash-$setId") { SessionViewModel(repository, setId) }
    var onSwapLanguageAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    AppScaffold(
        title = vm.title.ifBlank { "Flashcards" },
        onBack = onBack,
        actions = {
            if (vm.ready && !vm.missing && vm.cards.isNotEmpty()) {
                IconButton(
                    onClick = { onSwapLanguageAction?.invoke() },
                ) {
                    Icon(
                        Icons.Filled.SwapHoriz,
                        contentDescription = "Swap language direction",
                    )
                }
            }
        },
    ) { padding ->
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
                initialMissedOnly = initialMissedOnly,
                onBindSwapAction = { action -> onSwapLanguageAction = action },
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
    initialMissedOnly: Boolean = false,
    onBindSwapAction: (() -> Unit) -> Unit,
    onLogSession: (mode: String, correct: Int, total: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val validCardIds = remember(cards) { cards.map { it.id }.toSet() }

    // Words you said no to in the last 2 runs
    val missedInLast2Runs = remember(setId, validCardIds) {
        StudyMistakesManager.getMistakesInLastRuns(context, setId, 2, validCardIds)
    }

    var filterMissedOnly by remember(setId, initialMissedOnly) {
        mutableStateOf(initialMissedOnly && missedInLast2Runs.isNotEmpty())
    }

    val activeCards = remember(cards, filterMissedOnly, missedInLast2Runs) {
        if (filterMissedOnly && missedInLast2Runs.isNotEmpty()) {
            cards.filter { it.id in missedInLast2Runs }
        } else {
            cards
        }
    }

    val initialIds = remember(activeCards) { activeCards.map { it.id } }

    // Synchronously load saved session to eliminate any race condition or wipe
    val saved = remember(setId, initialIds) {
        FlashcardProgressManager.loadProgress(context, setId, initialIds)
    }

    var order by remember(setId, initialIds) { mutableStateOf(saved?.order ?: initialIds) }
    var index by remember(setId, initialIds) { mutableIntStateOf(saved?.index ?: 0) }
    var flipped by remember(setId, initialIds) { mutableStateOf(saved?.flipped ?: false) }
    var correctIds by remember(setId, initialIds) { mutableStateOf(saved?.correctIds ?: emptySet()) }
    var incorrectIds by remember(setId, initialIds) { mutableStateOf(saved?.incorrectIds ?: emptySet()) }
    var isReversed by remember(setId, initialIds) { mutableStateOf(saved?.isReversed ?: false) }
    var isFinished by remember(setId, initialIds) { mutableStateOf(false) }

    // Swipe gesture offset state
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX = remember { Animatable(0f) }

    val safeIndex = index.coerceIn(0, (order.size - 1).coerceAtLeast(0))
    val currentCardId = order.getOrNull(safeIndex)
    val card = activeCards.firstOrNull { it.id == currentCardId }

    // Function to reliably persist current progress
    fun persist(
        newIndex: Int = safeIndex,
        newFlipped: Boolean = flipped,
        newCorrect: Set<String> = correctIds,
        newIncorrect: Set<String> = incorrectIds,
        newReversed: Boolean = isReversed,
        newOrder: List<String> = order,
    ) {
        if (!isFinished && newOrder.isNotEmpty()) {
            FlashcardProgressManager.saveProgress(
                context,
                FlashcardProgress(
                    setId = setId,
                    index = newIndex,
                    order = newOrder,
                    flipped = newFlipped,
                    correctIds = newCorrect,
                    incorrectIds = newIncorrect,
                    isReversed = newReversed,
                ),
            )
        }
    }

    // Register swap action with app bar
    LaunchedEffect(isReversed, safeIndex, flipped, correctIds, incorrectIds, order) {
        onBindSwapAction {
            val nextRev = !isReversed
            isReversed = nextRev
            persist(newReversed = nextRev)
        }
    }

    val rotation by animateFloatAsState(if (flipped) 180f else 0f, label = "flip")
    val density = LocalDensity.current.density

    if (isFinished) {
        LaunchedEffect(Unit) {
            FlashcardProgressManager.clearProgress(context, setId)
            StudyMistakesManager.recordRun(context, setId, incorrectIds)
        }

        val total = order.size
        val correctCount = correctIds.size
        val incorrectCards = activeCards.filter { it.id in incorrectIds }
        val scorePercent = if (total > 0) (correctCount * 100) / total else 0

        FlashcardFinished(
            correctCount = correctCount,
            totalCount = total,
            scorePercent = scorePercent,
            incorrectCards = incorrectCards,
            languageAName = if (!isReversed) languageAName else languageBName,
            languageBName = if (!isReversed) languageBName else languageAName,
            onRestartAll = {
                order = initialIds
                index = 0
                flipped = false
                correctIds = emptySet()
                incorrectIds = emptySet()
                isFinished = false
                FlashcardProgressManager.clearProgress(context, setId)
            },
            onRestartMissed = {
                if (incorrectIds.isNotEmpty()) {
                    order = incorrectIds.toList()
                    index = 0
                    flipped = false
                    correctIds = emptySet()
                    incorrectIds = emptySet()
                    isFinished = false
                    FlashcardProgressManager.clearProgress(context, setId)
                }
            },
            onBack = onBack,
            modifier = modifier,
        )
        return
    }

    val progress = ((safeIndex + 1).toFloat() / order.size.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)

    val frontLang = if (!isReversed) languageAName else languageBName
    val backLang = if (!isReversed) languageBName else languageAName

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )

        // Option to switch between All Words and Missed in Last 2 Runs
        if (missedInLast2Runs.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (!filterMissedOnly) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable {
                        if (filterMissedOnly) {
                            filterMissedOnly = false
                            index = 0
                            flipped = false
                        }
                    },
                ) {
                    Text(
                        "All Cards (${cards.size})",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (!filterMissedOnly) FontWeight.Bold else FontWeight.Normal,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (filterMissedOnly) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable {
                        if (!filterMissedOnly) {
                            filterMissedOnly = true
                            index = 0
                            flipped = false
                        }
                    },
                ) {
                    Text(
                        "Missed in last 2 runs (${missedInLast2Runs.size})",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (filterMissedOnly) FontWeight.Bold else FontWeight.Normal,
                        color = if (filterMissedOnly) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Header: Card index, language direction chip, and live right/wrong scores
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Card ${safeIndex + 1} of ${order.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Language direction badge / swap toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable {
                        val nextRev = !isReversed
                        isReversed = nextRev
                        persist(newReversed = nextRev)
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "$frontLang → $backLang",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Icon(
                            Icons.Filled.SwapHoriz,
                            contentDescription = "Swap language direction",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Right & Wrong score counters
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                ) {
                    Text(
                        "✓ ${correctIds.size}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                ) {
                    Text(
                        "✗ ${incorrectIds.size}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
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
                                        val nextIdx = safeIndex + 1
                                        index = nextIdx
                                        flipped = false
                                        dragOffsetX = 0f
                                        animatedOffsetX.snapTo(0f)
                                        persist(newIndex = nextIdx, newFlipped = false)
                                    }
                                } else if (dragOffsetX > threshold && safeIndex > 0) {
                                    // Swipe right -> previous card
                                    scope.launch {
                                        animatedOffsetX.animateTo(400f, spring())
                                        val prevIdx = safeIndex - 1
                                        index = prevIdx
                                        flipped = false
                                        dragOffsetX = 0f
                                        animatedOffsetX.snapTo(0f)
                                        persist(newIndex = prevIdx, newFlipped = false)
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
                        // Only flip if not dragging
                        if (kotlin.math.abs(dragOffsetX) < 10f) {
                            val nextFlipped = !flipped
                            flipped = nextFlipped
                            persist(newFlipped = nextFlipped)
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
                        if (showFront) frontLang.uppercase() else backLang.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (showFront) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(0xFFE7C7B4)
                        },
                    )

                    val frontText = if (!isReversed) card?.languageA.orEmpty() else card?.languageB.orEmpty()
                    val backText = if (!isReversed) card?.languageB.orEmpty() else card?.languageA.orEmpty()

                    Text(
                        text = if (card == null) "" else if (showFront) frontText else backText,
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
                        if (flipped) "Tap to flip back • Swipe left/right" else "Tap to flip • Swipe left/right",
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
                            val nextIdx = safeIndex + 1
                            index = nextIdx
                            flipped = false
                            persist(newIndex = nextIdx, newFlipped = false, newCorrect = newCorrect, newIncorrect = newIncorrect)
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
                            val nextIdx = safeIndex + 1
                            index = nextIdx
                            flipped = false
                            persist(newIndex = nextIdx, newFlipped = false, newCorrect = newCorrect, newIncorrect = newIncorrect)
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

        // Bottom Navigation Controls: Prev, Next (Reset button removed)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (safeIndex > 0) {
                        val prevIdx = safeIndex - 1
                        index = prevIdx
                        flipped = false
                        persist(newIndex = prevIdx, newFlipped = false)
                    }
                },
                enabled = safeIndex > 0,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous card")
            }

            IconButton(
                onClick = {
                    if (safeIndex < order.lastIndex) {
                        val nextIdx = safeIndex + 1
                        index = nextIdx
                        flipped = false
                        persist(newIndex = nextIdx, newFlipped = false)
                    }
                },
                enabled = safeIndex < order.lastIndex,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next card")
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
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            items(incorrectCards, key = { it.id }) { card ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "${languageAName}: ${card.languageA}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "${languageBName}: ${card.languageB}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        if (card.notes.isNotBlank()) {
                            Text(
                                "Notes: ${card.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (incorrectCards.isNotEmpty()) {
                    Button(
                        onClick = onRestartMissed,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Practice Missed Cards (${incorrectCards.size})")
                    }
                }

                OutlinedButton(
                    onClick = onRestartAll,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Practice Whole Deck")
                }

                TextButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Back to Set")
                }
            }
        }
    }
}
