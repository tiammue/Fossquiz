package com.fossquiz.app.ui.study

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shuffle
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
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
    var onShuffleAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    AppScaffold(
        title = vm.title.ifBlank { "Flashcards" },
        onBack = onBack,
        actions = {
            if (vm.ready && !vm.missing && vm.cards.isNotEmpty()) {
                IconButton(
                    onClick = { onShuffleAction?.invoke() },
                ) {
                    Icon(
                        Icons.Filled.Shuffle,
                        contentDescription = "Shuffle cards",
                    )
                }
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
                onBindShuffleAction = { action -> onShuffleAction = action },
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
    onBindShuffleAction: (() -> Unit) -> Unit = {},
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

    // Swipe gesture offset state (2D: X and Y in untransformed screen space)
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX = remember { Animatable(0f) }
    val animatedOffsetY = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }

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

    val shuffleDeck: () -> Unit = {
        val shuffled = order.shuffled()
        order = shuffled
        index = 0
        flipped = false
        correctIds = emptySet()
        incorrectIds = emptySet()
        persist(
            newIndex = 0,
            newFlipped = false,
            newOrder = shuffled,
            newCorrect = emptySet(),
            newIncorrect = emptySet(),
        )
    }

    fun markWrong() {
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
    }

    fun markRight() {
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
    }

    // Register swap and shuffle actions with app bar
    LaunchedEffect(isReversed, safeIndex, flipped, correctIds, incorrectIds, order) {
        onBindSwapAction {
            val nextRev = !isReversed
            isReversed = nextRev
            persist(newReversed = nextRev)
        }
        onBindShuffleAction {
            shuffleDeck()
        }
    }

    val isCardFlipped = flipped || isHolding
    val rotation by animateFloatAsState(
        targetValue = if (isCardFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "flip",
    )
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
                order = incorrectCards.map { it.id }
                index = 0
                flipped = false
                correctIds = emptySet()
                incorrectIds = emptySet()
                isFinished = false
                FlashcardProgressManager.clearProgress(context, setId)
            },
            onBack = onBack,
            modifier = modifier,
        )
        return
    }

    val frontLang = if (!isReversed) languageAName.ifBlank { "Language A" } else languageBName.ifBlank { "Language B" }
    val backLang = if (!isReversed) languageBName.ifBlank { "Language B" } else languageAName.ifBlank { "Language A" }

    // Live swipe displacement in screen coordinates
    val totalDragX = dragOffsetX + animatedOffsetX.value
    val totalDragY = dragOffsetY + animatedOffsetY.value
    val absDragX = kotlin.math.abs(totalDragX)
    val absDragY = kotlin.math.abs(totalDragY)

    // Swipe up or right -> Got it (pass)
    val isSwipePass = (absDragX >= 35f || absDragY >= 35f) && (
        (absDragX >= absDragY && totalDragX > 0) || (absDragY > absDragX && totalDragY < 0)
    )
    // Swipe down or left -> No (fail)
    val isSwipeFail = (absDragX >= 35f || absDragY >= 35f) && (
        (absDragX >= absDragY && totalDragX < 0) || (absDragY > absDragX && totalDragY > 0)
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Overall Deck Progress Bar
        val progress = if (order.isNotEmpty()) (safeIndex + 1).toFloat() / order.size else 0f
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${safeIndex + 1} / ${order.size}",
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
            // Static background card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .offset(y = 14.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {}

            // Gesture Container Box: 100% UNTRANSFORMED SCREEN COORDINATES
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .pointerInput(safeIndex, order.size, card?.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            isHolding = true
                            var dragX = 0f
                            var dragY = 0f
                            val pointerId = down.id

                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) {
                                    break
                                }
                                val pan = change.positionChange()
                                if (pan.x != 0f || pan.y != 0f) {
                                    dragX += pan.x
                                    dragY += pan.y
                                    dragOffsetX = dragX
                                    dragOffsetY = dragY
                                    change.consume()
                                }
                            }

                            // Pointer released or cancelled -> release to turn back over
                            isHolding = false
                            val threshold = 60.dp.toPx()
                            val finalAbsX = kotlin.math.abs(dragX)
                            val finalAbsY = kotlin.math.abs(dragY)

                            if (finalAbsX >= threshold || finalAbsY >= threshold) {
                                if (finalAbsX >= finalAbsY) {
                                    if (dragX > 0) {
                                        // Swiped Right -> Got it!
                                        scope.launch {
                                            animatedOffsetX.snapTo(dragX)
                                            animatedOffsetY.snapTo(dragY)
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                            animatedOffsetX.animateTo(700f, spring())
                                            animatedOffsetX.snapTo(0f)
                                            animatedOffsetY.snapTo(0f)
                                            markRight()
                                        }
                                    } else {
                                        // Swiped Left -> No!
                                        scope.launch {
                                            animatedOffsetX.snapTo(dragX)
                                            animatedOffsetY.snapTo(dragY)
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                            animatedOffsetX.animateTo(-700f, spring())
                                            animatedOffsetX.snapTo(0f)
                                            animatedOffsetY.snapTo(0f)
                                            markWrong()
                                        }
                                    }
                                } else {
                                    if (dragY < 0) {
                                        // Swiped Up -> Got it!
                                        scope.launch {
                                            animatedOffsetX.snapTo(dragX)
                                            animatedOffsetY.snapTo(dragY)
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                            animatedOffsetY.animateTo(-700f, spring())
                                            animatedOffsetX.snapTo(0f)
                                            animatedOffsetY.snapTo(0f)
                                            markRight()
                                        }
                                    } else {
                                        // Swiped Down -> No!
                                        scope.launch {
                                            animatedOffsetX.snapTo(dragX)
                                            animatedOffsetY.snapTo(dragY)
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                            animatedOffsetY.animateTo(700f, spring())
                                            animatedOffsetX.snapTo(0f)
                                            animatedOffsetY.snapTo(0f)
                                            markWrong()
                                        }
                                    }
                                }
                            } else {
                                // Did not meet swipe threshold: release to turn back over and snap to center
                                flipped = false
                                scope.launch {
                                    animatedOffsetX.snapTo(dragX)
                                    animatedOffsetY.snapTo(dragY)
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                    launch { animatedOffsetX.animateTo(0f, spring()) }
                                    launch { animatedOffsetY.animateTo(0f, spring()) }
                                }
                            }
                        }
                    },
            ) {
                // Interactive Card Surface (Offset & 3D Flip)
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset {
                            IntOffset(
                                x = totalDragX.roundToInt(),
                                y = totalDragY.roundToInt(),
                            )
                        }
                        .graphicsLayer {
                            rotationY = rotation
                            rotationZ = (totalDragX / 30f).coerceIn(-15f, 15f)
                            cameraDistance = 12f * density
                        },
                    shape = MaterialTheme.shapes.large,
                    color = if (rotation <= 90f) MaterialTheme.colorScheme.surface else Color(0xFF1A3330),
                    border = BorderStroke(
                        width = if (isSwipePass || isSwipeFail) 2.dp else 1.dp,
                        color = when {
                            isSwipePass -> Color(0xFF4CAF50).copy(alpha = 0.85f)
                            isSwipeFail -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        },
                    ),
                ) {
                    val showFront = rotation <= 90f
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { if (!showFront) rotationY = 180f }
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
                            text = "Hold down to flip • Release to turn back\nSwipe ↗ or Right: Got it • Swipe ↙ or Left: No",
                            modifier = Modifier.padding(top = 18.dp),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            color = if (showFront) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                Color(0xFFD5E4DE)
                            },
                        )
                    }
                }

                // Dynamic swipe feedback badges (Outside graphicsLayer: never horizontally mirrored)
                if (isSwipePass) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF2E7D32).copy(alpha = 0.95f),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset {
                                IntOffset(
                                    x = totalDragX.roundToInt(),
                                    y = totalDragY.roundToInt(),
                                )
                            }
                            .padding(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("GOT IT", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (isSwipeFail) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.95f),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(
                                    x = totalDragX.roundToInt(),
                                    y = totalDragY.roundToInt(),
                                )
                            }
                            .padding(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("NO", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Right / Wrong Scoring Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = { markWrong() },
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
                onClick = { markRight() },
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

        // Bottom Navigation Controls: Prev, Shuffle, Next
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
                onClick = shuffleDeck,
                enabled = order.size > 1,
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle cards")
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
