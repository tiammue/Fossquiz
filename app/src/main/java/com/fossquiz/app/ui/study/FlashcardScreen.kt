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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.CardStatEntity
import com.fossquiz.app.data.DifficultWordsPolicy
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
    source: StudySource,
    initialMissedOnly: Boolean = false,
    onBack: () -> Unit,
) {
    val vm = viewModel(key = "flash-${source.key}") { SessionViewModel(repository, source) }
    var onSwapLanguageAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var onShuffleAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(vm.statusBanner) {
        val msg = vm.statusBanner ?: return@LaunchedEffect
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(msg, duration = SnackbarDuration.Short)
        vm.clearStatusBanner()
    }

    AppScaffold(
        title = vm.title.ifBlank { "Flashcards" },
        onBack = onBack,
        snackbarHostState = snackbar,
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
                title = if (vm.isDifficultMode) "No difficult words" else "Nothing to flip",
                body = if (vm.isDifficultMode) {
                    "You have mastered all difficult words in this list!"
                } else {
                    "Add Language A and Language B on a card first."
                },
                modifier = Modifier.padding(padding),
                actionLabel = "Back",
                onAction = onBack,
            )
            else -> FlashDeck(
                vm = vm,
                initialMissedOnly = initialMissedOnly,
                onBindSwapAction = { action -> onSwapLanguageAction = action },
                onBindShuffleAction = { action -> onShuffleAction = action },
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
    vm: SessionViewModel,
    initialMissedOnly: Boolean = false,
    onBindSwapAction: (() -> Unit) -> Unit,
    onBindShuffleAction: (() -> Unit) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cards = vm.cards
    val singleSetId = vm.singleSetId
    val validCardIds = remember(cards) { cards.map { it.id }.toSet() }

    // For single-set mode, still support filtering by recent misses in last 2 runs
    val missedInLast2Runs = remember(singleSetId, validCardIds) {
        if (singleSetId != null) {
            StudyMistakesManager.getMistakesInLastRuns(context, singleSetId, 2, validCardIds)
        } else {
            emptySet()
        }
    }

    var filterMissedOnly by remember(vm.source.key, initialMissedOnly) {
        mutableStateOf(singleSetId != null && initialMissedOnly && missedInLast2Runs.isNotEmpty())
    }

    val activeCards = remember(cards, filterMissedOnly, missedInLast2Runs) {
        if (filterMissedOnly && missedInLast2Runs.isNotEmpty()) {
            cards.filter { it.id in missedInLast2Runs }
        } else {
            cards
        }
    }

    val initialIds = remember(activeCards) { activeCards.map { it.id } }

    // Separate persistence key per mode so missed/difficult sessions never overwrite full-deck progress
    val progressKey: String? = remember(vm.source, filterMissedOnly) {
        when {
            filterMissedOnly -> null
            vm.source is StudySource.SingleSet -> vm.source.setId
            vm.source is StudySource.MultiSet -> "multi_${vm.source.key.hashCode()}"
            else -> null
        }
    }

    val saved = remember(progressKey, initialIds) {
        if (progressKey != null) {
            FlashcardProgressManager.loadProgress(context, progressKey, initialIds)
        } else {
            null
        }
    }

    var order by remember(progressKey, initialIds) {
        mutableStateOf(saved?.order ?: if (vm.isMultiSet) initialIds.shuffled() else initialIds)
    }
    var index by remember(progressKey, initialIds) { mutableIntStateOf(saved?.index ?: 0) }
    var flipped by remember(progressKey, initialIds) { mutableStateOf(saved?.flipped ?: false) }
    var correctIds by remember(progressKey, initialIds) { mutableStateOf(saved?.correctIds ?: emptySet()) }
    var incorrectIds by remember(progressKey, initialIds) { mutableStateOf(saved?.incorrectIds ?: emptySet()) }
    var isReversed by remember(progressKey, initialIds) { mutableStateOf(saved?.isReversed ?: false) }
    var isFinished by remember(progressKey, initialIds) { mutableStateOf(false) }
    var sessionStartedAt by remember(progressKey, initialIds) { mutableStateOf(System.currentTimeMillis()) }

    // Swipe gesture offset state (2D: X and Y in untransformed screen space)
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX = remember { Animatable(0f) }
    val animatedOffsetY = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var isAnimatingOut by remember { mutableStateOf(false) }

    val safeIndex = index.coerceIn(0, (order.size - 1).coerceAtLeast(0))
    val currentCardId = order.getOrNull(safeIndex)
    val card = activeCards.firstOrNull { it.id == currentCardId }
    val currentStat: CardStatEntity? = card?.let { vm.cardStats[it.id] }
    val isCurrentDifficult = currentStat?.isDifficult == true

    fun persist(
        newIndex: Int = safeIndex,
        newFlipped: Boolean = flipped,
        newCorrect: Set<String> = correctIds,
        newIncorrect: Set<String> = incorrectIds,
        newReversed: Boolean = isReversed,
        newOrder: List<String> = order,
    ) {
        val key = progressKey ?: return
        if (!isFinished && newOrder.isNotEmpty()) {
            FlashcardProgressManager.saveProgress(
                context = context,
                progress = FlashcardProgress(
                    setId = key,
                    index = newIndex,
                    order = newOrder,
                    flipped = newFlipped,
                    correctIds = newCorrect,
                    incorrectIds = newIncorrect,
                    isReversed = newReversed,
                ),
                updateLastStudied = vm.isSingleSet,
            )
        }
    }

    val shuffleDeck: () -> Unit = {
        if (!isAnimatingOut && order.size > 1) {
            val shuffled = order.shuffled()
            order = shuffled
            index = 0
            flipped = false
            correctIds = emptySet()
            incorrectIds = emptySet()
            isFinished = false
            sessionStartedAt = System.currentTimeMillis()
            persist(
                newIndex = 0,
                newFlipped = false,
                newOrder = shuffled,
                newCorrect = emptySet(),
                newIncorrect = emptySet(),
            )
        }
    }

    fun finishRun(finalCorrect: Set<String>, finalIncorrect: Set<String>) {
        val durationSec = ((System.currentTimeMillis() - sessionStartedAt) / 1000L).coerceAtLeast(0L)
        vm.logStudySession("flashcards", finalCorrect.size, order.size, durationSeconds = durationSec)
        if (progressKey != null) {
            FlashcardProgressManager.clearProgress(context, progressKey)
        }
        if (singleSetId != null && !filterMissedOnly) {
            StudyMistakesManager.recordRun(context, singleSetId, finalIncorrect)
        }
        isFinished = true
    }

    fun markWrong() {
        val current = card ?: return
        val newIncorrect = incorrectIds + current.id
        val newCorrect = correctIds - current.id
        incorrectIds = newIncorrect
        correctIds = newCorrect
        vm.recordCardResult(current, correct = false)

        if (safeIndex < order.lastIndex) {
            val nextIdx = safeIndex + 1
            index = nextIdx
            flipped = false
            persist(newIndex = nextIdx, newFlipped = false, newCorrect = newCorrect, newIncorrect = newIncorrect)
        } else {
            finishRun(newCorrect, newIncorrect)
        }
    }

    fun markRight() {
        val current = card ?: return
        val newCorrect = correctIds + current.id
        val newIncorrect = incorrectIds - current.id
        correctIds = newCorrect
        incorrectIds = newIncorrect
        vm.recordCardResult(current, correct = true)

        if (safeIndex < order.lastIndex) {
            val nextIdx = safeIndex + 1
            index = nextIdx
            flipped = false
            persist(newIndex = nextIdx, newFlipped = false, newCorrect = newCorrect, newIncorrect = newIncorrect)
        } else {
            finishRun(newCorrect, newIncorrect)
        }
    }

    LaunchedEffect(isReversed, safeIndex, flipped, correctIds, incorrectIds, order, isAnimatingOut) {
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
        val total = order.size
        val correctCount = correctIds.size
        val incorrectCards = activeCards.filter { it.id in incorrectIds }
        val scorePercent = if (total > 0) (correctCount * 100) / total else 0

        FlashcardFinished(
            correctCount = correctCount,
            totalCount = total,
            scorePercent = scorePercent,
            incorrectCards = incorrectCards,
            isReversed = isReversed,
            languageNamesFor = { c -> vm.languageNamesFor(c) },
            backLabel = if (vm.isSingleSet) "Back to Set" else "Done",
            onRestartAll = {
                order = if (vm.isMultiSet) initialIds.shuffled() else initialIds
                index = 0
                flipped = false
                correctIds = emptySet()
                incorrectIds = emptySet()
                isFinished = false
                sessionStartedAt = System.currentTimeMillis()
                if (progressKey != null) FlashcardProgressManager.clearProgress(context, progressKey)
            },
            onRestartMissed = {
                order = incorrectCards.map { it.id }
                index = 0
                flipped = false
                correctIds = emptySet()
                incorrectIds = emptySet()
                isFinished = false
                sessionStartedAt = System.currentTimeMillis()
                if (progressKey != null) FlashcardProgressManager.clearProgress(context, progressKey)
            },
            onBack = onBack,
            modifier = modifier,
        )
        return
    }

    val (cardLangA, cardLangB) = vm.languageNamesFor(card)
    val frontLang = if (!isReversed) cardLangA else cardLangB
    val backLang = if (!isReversed) cardLangB else cardLangA
    val sourceSetTitle = if (vm.hasMultipleSources) vm.setTitleFor(card) else null

    val totalDragX = dragOffsetX + animatedOffsetX.value
    val totalDragY = dragOffsetY + animatedOffsetY.value
    val absDragX = kotlin.math.abs(totalDragX)
    val absDragY = kotlin.math.abs(totalDragY)

    val isSwipePass = (absDragX >= 35f || absDragY >= 35f) && (
        (absDragX >= absDragY && totalDragX > 0) || (absDragY > absDragX && totalDragY < 0)
        )
    val isSwipeFail = (absDragX >= 35f || absDragY >= 35f) && (
        (absDragX >= absDragY && totalDragX < 0) || (absDragY > absDragX && totalDragY > 0)
        )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val progress = if (order.isNotEmpty()) (safeIndex + 1).toFloat() / order.size else 0f
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )

        if (singleSetId != null && missedInLast2Runs.isNotEmpty()) {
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
                        }
                    },
                ) {
                    Text(
                        "All Cards (${cards.size})",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (!filterMissedOnly) FontWeight.Bold else FontWeight.Normal,
                        color = if (!filterMissedOnly) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (filterMissedOnly) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable {
                        if (!filterMissedOnly) {
                            filterMissedOnly = true
                        }
                    },
                ) {
                    Text(
                        "Recent misses (${missedInLast2Runs.size})",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (filterMissedOnly) FontWeight.Bold else FontWeight.Normal,
                        color = if (filterMissedOnly) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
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
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${safeIndex + 1} / ${order.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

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
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "$frontLang \u2192 $backLang",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                ) {
                    Text(
                        "\u2713 ${correctIds.size}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                ) {
                    Text(
                        "\u2717 ${incorrectIds.size}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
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
                    .height(290.dp)
                    .offset(y = 14.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {}

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .pointerInput(safeIndex, order.size, card?.id, isAnimatingOut) {
                        if (isAnimatingOut) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (isAnimatingOut) return@awaitEachGesture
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

                            isHolding = false
                            val threshold = 60.dp.toPx()
                            val finalAbsX = kotlin.math.abs(dragX)
                            val finalAbsY = kotlin.math.abs(dragY)

                            if (finalAbsX >= threshold || finalAbsY >= threshold) {
                                isAnimatingOut = true
                                val isPass = (finalAbsX >= finalAbsY && dragX > 0) || (finalAbsY > finalAbsX && dragY < 0)
                                val targetX = if (finalAbsX >= finalAbsY) (if (dragX > 0) 720f else -720f) else dragX
                                val targetY = if (finalAbsY > finalAbsX) (if (dragY < 0) -720f else 720f) else dragY
                                scope.launch {
                                    try {
                                        animatedOffsetX.snapTo(dragX)
                                        animatedOffsetY.snapTo(dragY)
                                        dragOffsetX = 0f
                                        dragOffsetY = 0f
                                        if (finalAbsX >= finalAbsY) {
                                            animatedOffsetX.animateTo(targetX, spring())
                                        } else {
                                            animatedOffsetY.animateTo(targetY, spring())
                                        }
                                        animatedOffsetX.snapTo(0f)
                                        animatedOffsetY.snapTo(0f)
                                        if (isPass) markRight() else markWrong()
                                    } finally {
                                        isAnimatingOut = false
                                    }
                                }
                            } else {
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
                            isSwipePass -> MaterialTheme.colorScheme.secondary
                            isSwipeFail -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        },
                    ),
                ) {
                    val showFront = rotation <= 90f
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { if (!showFront) rotationY = 180f },
                    ) {
                        // Top metadata inside card: source unit badge & difficult mastery indicator
                        if (sourceSetTitle != null || (vm.isDifficultMode && currentStat != null)) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (sourceSetTitle != null) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (showFront) {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                                        } else {
                                            Color.White.copy(alpha = 0.14f)
                                        },
                                    ) {
                                        Text(
                                            text = sourceSetTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (showFront) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFD5E4DE),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                if (vm.isDifficultMode && currentStat != null && currentStat.isDifficult) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (showFront) {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            Color.White.copy(alpha = 0.14f)
                                        },
                                    ) {
                                        Text(
                                            text = "${currentStat.consecutiveCorrect}/${DifficultWordsPolicy.GRADUATION_STREAK} to master",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (showFront) MaterialTheme.colorScheme.onSecondaryContainer else Color(0xFFD5E4DE),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 38.dp),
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
                            val mainText = if (card == null) "" else if (showFront) frontText else backText
                            val mainTextStyle = when {
                                mainText.length > 120 -> MaterialTheme.typography.bodyLarge
                                mainText.length > 48 -> MaterialTheme.typography.titleLarge
                                else -> MaterialTheme.typography.headlineMedium
                            }

                            Text(
                                text = mainText,
                                modifier = Modifier.padding(top = 12.dp),
                                style = mainTextStyle,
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
                                text = "Hold to flip \u2022 Release to turn back\nSwipe \u2191/\u2192 Got it \u2022 \u2193/\u2190 Again",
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
                }

                // Dynamic swipe feedback badges (outside graphicsLayer so never mirrored)
                if (isSwipePass) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondary,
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
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("GOT IT", color = MaterialTheme.colorScheme.onSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (isSwipeFail) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.error,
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
                            Icon(Icons.Filled.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AGAIN", color = MaterialTheme.colorScheme.onError, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
                onClick = { if (!isAnimatingOut) markWrong() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Missed it", maxLines = 1)
            }

            Button(
                onClick = { if (!isAnimatingOut) markRight() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Got it", maxLines = 1)
            }
        }

        // Bottom Navigation Controls: Prev, Difficult Toggle, Shuffle, Next
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (!isAnimatingOut && safeIndex > 0) {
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

            if (vm.supportsCardStats) {
                IconButton(
                    onClick = { card?.let { vm.toggleCardDifficult(it) } },
                    enabled = card != null,
                ) {
                    Icon(
                        imageVector = if (isCurrentDifficult) Icons.Filled.LocalFireDepartment else Icons.Outlined.LocalFireDepartment,
                        contentDescription = if (isCurrentDifficult) "Remove from difficult words" else "Add to difficult words",
                        tint = if (isCurrentDifficult) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            IconButton(
                onClick = shuffleDeck,
                enabled = order.size > 1,
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle cards")
            }

            IconButton(
                onClick = {
                    if (!isAnimatingOut && safeIndex < order.lastIndex) {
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
    isReversed: Boolean,
    languageNamesFor: (CardEntity) -> Pair<String, String>,
    backLabel: String,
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
                    "Deck Completed!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Serif,
                )
                Text(
                    "$scorePercent% score \u2022 $correctCount right, ${totalCount - correctCount} missed of $totalCount cards",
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
                val (langA, langB) = languageNamesFor(card)
                val firstLabel = if (!isReversed) langA else langB
                val firstVal = if (!isReversed) card.languageA else card.languageB
                val secondLabel = if (!isReversed) langB else langA
                val secondVal = if (!isReversed) card.languageB else card.languageA

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "$firstLabel: $firstVal",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "$secondLabel: $secondVal",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        if (card.notes.isNotBlank()) {
                            Text(
                                "Notes: ${card.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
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
                    Text(backLabel)
                }
            }
        }
    }
}
