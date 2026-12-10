package com.fossquiz.app.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fossquiz.app.data.LibrarySet
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.data.StudySessionEntity
import com.fossquiz.app.ui.AppScaffold
import com.fossquiz.app.ui.ConfirmDialog
import com.fossquiz.app.ui.EmptyMessage
import com.fossquiz.app.ui.LoadingBox
import com.fossquiz.app.ui.formatSessionTime
import com.fossquiz.app.ui.formatShortDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class HistoryUiState(
    val loaded: Boolean = false,
    val sessions: List<StudySessionEntity> = emptyList(),
    val sets: List<LibrarySet> = emptyList(),
    val selectedSetId: String? = null,
    val selectedMode: String? = null,
)

class HistoryViewModel(
    private val repository: StudyRepository,
    initialSetId: String? = null,
) : ViewModel() {
    private val _selectedSetId = MutableStateFlow<String?>(initialSetId)
    private val _selectedMode = MutableStateFlow<String?>(null)

    val state: StateFlow<HistoryUiState> = combine(
        repository.observeHistory(),
        repository.observeLibrary(),
        _selectedSetId,
        _selectedMode,
    ) { sessions, sets, selectedSetId, selectedMode ->
        HistoryUiState(
            loaded = true,
            sessions = sessions,
            sets = sets,
            selectedSetId = selectedSetId,
            selectedMode = selectedMode,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun selectSet(id: String?) {
        _selectedSetId.value = id
    }

    fun selectMode(mode: String?) {
        _selectedMode.value = mode
    }

    fun deleteSession(id: String) {
        viewModelScope.launch {
            repository.deleteSession(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }
}

@Composable
fun HistoryRoute(
    repository: StudyRepository,
    initialSetId: String? = null,
    onBack: () -> Unit,
) {
    val vm = viewModel(key = "history-$initialSetId") { HistoryViewModel(repository, initialSetId) }
    val state by vm.state.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }

    AppScaffold(
        title = "Study History & Stats",
        onBack = onBack,
        actions = {
            if (state.sessions.isNotEmpty()) {
                IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear all history")
                }
            }
        },
    ) { padding ->
        if (!state.loaded) {
            LoadingBox(Modifier.padding(padding))
            return@AppScaffold
        }

        if (confirmClear) {
            ConfirmDialog(
                title = "Clear study history?",
                body = "This will permanently remove all study logs and reset your stats.",
                confirmLabel = "Clear history",
                destructive = true,
                onConfirm = {
                    vm.clearAll()
                    confirmClear = false
                },
                onDismiss = { confirmClear = false },
            )
        }

        val filteredSessions = state.sessions.filter { s ->
            (state.selectedSetId == null || s.setId == state.selectedSetId) &&
                (state.selectedMode == null || s.mode.equals(state.selectedMode, ignoreCase = true))
        }

        HistoryContent(
            allSessions = state.sessions,
            filteredSessions = filteredSessions,
            sets = state.sets,
            selectedSetId = state.selectedSetId,
            selectedMode = state.selectedMode,
            onSelectSet = vm::selectSet,
            onSelectMode = vm::selectMode,
            onDeleteSession = vm::deleteSession,
            onBack = onBack,
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
private fun HistoryContent(
    allSessions: List<StudySessionEntity>,
    filteredSessions: List<StudySessionEntity>,
    sets: List<LibrarySet>,
    selectedSetId: String?,
    selectedMode: String?,
    onSelectSet: (String?) -> Unit,
    onSelectMode: (String?) -> Unit,
    onDeleteSession: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (allSessions.isEmpty()) {
        EmptyMessage(
            title = "No study history yet",
            body = "Practice with flashcards, tests, or learn mode to start seeing graphs, accuracy scores, and streaks!",
            modifier = modifier.fillMaxSize().padding(24.dp),
            actionLabel = "Back to sets",
            onAction = onBack,
        )
        return
    }

    val totalCards = filteredSessions.sumOf { it.totalCount }
    val correctCards = filteredSessions.sumOf { it.correctCount }
    val incorrectCards = totalCards - correctCards
    val overallAccuracy = if (totalCards > 0) (correctCards * 100) / totalCards else 0

    // Calculate streak in days
    val streakDays = calculateStreakDays(allSessions)

    // Calculate daily activity for last 7 days
    val today = LocalDate.now()
    val dailyActivity = (6 downTo 0).map { daysAgo ->
        val date = today.minusDays(daysAgo.toLong())
        val count = allSessions.count { s ->
            Instant.ofEpochMilli(s.timestamp).atZone(ZoneId.systemDefault()).toLocalDate() == date
        }
        val cards = allSessions.filter { s ->
            Instant.ofEpochMilli(s.timestamp).atZone(ZoneId.systemDefault()).toLocalDate() == date
        }.sumOf { it.totalCount }
        Triple(date, count, cards)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Filter Chips Row (Set and Study Mode)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Set Filter Chips
                if (sets.size > 1) {
                    Text(
                        "Filter by Set",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSetId == null,
                                onClick = { onSelectSet(null) },
                                label = { Text("All Sets (${allSessions.size})") },
                            )
                        }
                        items(sets) { library ->
                            val count = allSessions.count { it.setId == library.set.id }
                            FilterChip(
                                selected = selectedSetId == library.set.id,
                                onClick = {
                                    onSelectSet(if (selectedSetId == library.set.id) null else library.set.id)
                                },
                                label = { Text("${library.set.title} ($count)") },
                            )
                        }
                    }
                }

                // Mode Filter Chips (scrollable so narrow screens never clip)
                Text(
                    "Study Mode",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedMode == null,
                            onClick = { onSelectMode(null) },
                            label = { Text("All") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedMode == "flashcards",
                            onClick = { onSelectMode(if (selectedMode == "flashcards") null else "flashcards") },
                            label = { Text("Flashcards") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedMode == "learn",
                            onClick = { onSelectMode(if (selectedMode == "learn") null else "learn") },
                            label = { Text("Learn") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedMode == "match",
                            onClick = { onSelectMode(if (selectedMode == "match") null else "match") },
                            label = { Text("Match") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedMode == "test",
                            onClick = { onSelectMode(if (selectedMode == "test") null else "test") },
                            label = { Text("Test") },
                        )
                    }
                }
            }
        }

        if (filteredSessions.isEmpty()) {
            item {
                EmptyMessage(
                    title = "No matching sessions",
                    body = "No study sessions match the active filter. Try another set or mode.",
                    actionLabel = "Reset filters",
                    onAction = {
                        onSelectSet(null)
                        onSelectMode(null)
                    },
                )
            }
            return@LazyColumn
        }

        // 2. Summary KPI Metric Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricCard(
                    title = "Accuracy",
                    value = "$overallAccuracy%",
                    subtitle = "$correctCards right / $totalCards cards",
                    color = when {
                        overallAccuracy >= 80 -> MaterialTheme.colorScheme.secondary
                        overallAccuracy >= 60 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.weight(1f),
                )
                MetricCard(
                    title = "Sessions",
                    value = "${filteredSessions.size}",
                    subtitle = if (streakDays > 0) "$streakDays day streak 🔥" else "Keep it up!",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 3. Graph 1: Score Trend Over Time (Canvas Line Chart with area gradient)
        if (filteredSessions.size >= 2) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "Score Performance Trend",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            "Accuracy scores over recent study sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        ScoreTrendChart(
                            sessions = filteredSessions.take(20).reversed(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .padding(top = 8.dp),
                        )
                    }
                }
            }
        }

        // 4. Graph 2: Right vs Wrong Donut Chart & Breakdown
        if (totalCards > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Filled.PieChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "Answers Breakdown",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        RightWrongDonutChart(
                            correct = correctCards,
                            incorrect = incorrectCards,
                            total = totalCards,
                            accuracy = overallAccuracy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                        )
                    }
                }
            }
        }

        // 5. Graph 3: Weekly Activity Bar Chart (Last 7 Days)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.Today,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "Weekly Activity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        "Study sessions completed over the last 7 days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    StudyActivityBarChart(
                        activity = dailyActivity,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .padding(top = 8.dp),
                    )
                }
            }
        }

        // 6. Detailed Session History Log
        item {
            Text(
                "Recent Sessions (${filteredSessions.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        items(filteredSessions, key = { it.id }) { session ->
            SessionHistoryRow(
                session = session,
                onDelete = { onDeleteSession(session.id) },
            )
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                color = color,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Score Trend Line Chart with gradient fill under curve.
 */
@Composable
private fun ScoreTrendChart(
    sessions: List<StudySessionEntity>,
    modifier: Modifier = Modifier,
) {
    var selectedIndex by remember(sessions) { mutableIntStateOf(-1) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

    val scores = remember(sessions) { sessions.map { it.scorePercent } }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(sessions) {
                    detectTapGestures { offset ->
                        if (sessions.isEmpty()) return@detectTapGestures
                        val padX = 10.dp.toPx()
                        val plotW = (size.width - padX * 2).coerceAtLeast(1f)
                        val stepX = plotW / (sessions.size - 1).coerceAtLeast(1)
                        val idx = (((offset.x - padX) / stepX) + 0.5f).toInt().coerceIn(0, sessions.lastIndex)
                        selectedIndex = if (selectedIndex == idx) -1 else idx
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val padX = 10.dp.toPx()
            val padTop = 18.dp.toPx()
            val padBottom = 18.dp.toPx()
            val plotW = (w - padX * 2).coerceAtLeast(1f)
            val plotH = (h - padTop - padBottom).coerceAtLeast(1f)

            val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { pct ->
                val y = padTop + plotH * (1f - pct)
                drawLine(
                    color = gridColor,
                    start = Offset(padX, y),
                    end = Offset(w - padX, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashedEffect,
                )
            }

            if (scores.size < 2) return@Canvas

            val stepX = plotW / (scores.size - 1).toFloat()
            val points = scores.mapIndexed { idx, score ->
                val normScore = (score / 100f).coerceIn(0f, 1f)
                val x = padX + idx * stepX
                val y = padTop + plotH * (1f - normScore)
                Offset(x, y)
            }

            val fillPath = Path().apply {
                moveTo(points.first().x, padTop + plotH)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, padTop + plotH)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.32f),
                        primaryColor.copy(alpha = 0.02f),
                    ),
                    startY = padTop,
                    endY = padTop + plotH,
                ),
            )

            val strokePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    val p0 = points[i - 1]
                    val p1 = points[i]
                    val cx = (p0.x + p1.x) / 2
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }
            drawPath(
                path = strokePath,
                color = primaryColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )

            points.forEachIndexed { i, pt ->
                val isSelected = i == selectedIndex
                drawCircle(
                    color = surfaceColor,
                    radius = if (isSelected) 6.dp.toPx() else 4.dp.toPx(),
                    center = pt,
                )
                drawCircle(
                    color = if (scores[i] >= 80) secondaryColor else primaryColor,
                    radius = if (isSelected) 4.5.dp.toPx() else 3.dp.toPx(),
                    center = pt,
                )
            }
        }

        // Tooltip or label overlay if a point is tapped
        if (selectedIndex in sessions.indices) {
            val session = sessions[selectedIndex]
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 2.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
            ) {
                Text(
                    text = "${session.scorePercent}% • ${session.correctCount}/${session.totalCount} right • ${formatShortDate(session.timestamp)}",
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * Donut Chart showing Right vs Wrong cards proportion and accuracy.
 */
@Composable
private fun RightWrongDonutChart(
    correct: Int,
    incorrect: Int,
    total: Int,
    accuracy: Int,
    modifier: Modifier = Modifier,
) {
    val correctColor = MaterialTheme.colorScheme.secondary
    val incorrectColor = MaterialTheme.colorScheme.error
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        // Donut Arc with Center Text
        Box(
            modifier = Modifier.size(130.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val strokeWidth = 14.dp.toPx()
                val radius = (size.minDimension - strokeWidth) / 2
                val center = Offset(size.width / 2, size.height / 2)
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2, radius * 2)

                if (total == 0) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(strokeWidth, cap = StrokeCap.Round),
                        topLeft = topLeft,
                        size = arcSize,
                    )
                } else {
                    val correctAngle = (correct.toFloat() / total.toFloat()) * 360f
                    val incorrectAngle = (incorrect.toFloat() / total.toFloat()) * 360f

                    // Correct slice
                    drawArc(
                        color = correctColor,
                        startAngle = -90f,
                        sweepAngle = correctAngle,
                        useCenter = false,
                        style = Stroke(strokeWidth, cap = StrokeCap.Round),
                        topLeft = topLeft,
                        size = arcSize,
                    )

                    // Incorrect slice
                    if (incorrect > 0) {
                        drawArc(
                            color = incorrectColor,
                            startAngle = -90f + correctAngle,
                            sweepAngle = incorrectAngle,
                            useCenter = false,
                            style = Stroke(strokeWidth, cap = StrokeCap.Round),
                            topLeft = topLeft,
                            size = arcSize,
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "$accuracy%",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                )
                Text(
                    "Score",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Legend
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val rightPct = if (total > 0) (correct * 100) / total else 0
            val wrongPct = if (total > 0) 100 - rightPct else 0

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(correctColor, CircleShape),
                )
                Column {
                    Text(
                        "$correct Correct",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "$rightPct% of total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(incorrectColor, CircleShape),
                )
                Column {
                    Text(
                        "$incorrect Incorrect",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "$wrongPct% of total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Bar Chart of study activity over the last 7 days.
 */
@Composable
private fun StudyActivityBarChart(
    activity: List<Triple<LocalDate, Int, Int>>,
    modifier: Modifier = Modifier,
) {
    val maxCount = (activity.maxOfOrNull { it.second } ?: 1).coerceAtLeast(4)
    val today = LocalDate.now()
    val primaryColor = MaterialTheme.colorScheme.primary
    val defaultBarColor = MaterialTheme.colorScheme.primaryContainer

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        activity.forEach { (date, sessionCount, cardCount) ->
            val isToday = date == today
            val fraction = (sessionCount.toFloat() / maxCount.toFloat()).coerceIn(0.08f, 1f)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            ) {
                if (sessionCount > 0) {
                    Text(
                        "$sessionCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = if (isToday) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(2.dp))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((75 * fraction).dp)
                        .background(
                            color = if (sessionCount == 0) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            } else if (isToday) {
                                primaryColor
                            } else {
                                defaultBarColor
                            },
                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                        ),
                )

                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isToday) "Today" else date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SessionHistoryRow(
    session: StudySessionEntity,
    onDelete: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = when (session.mode.lowercase()) {
                            "flashcards" -> MaterialTheme.colorScheme.tertiaryContainer
                            "test" -> MaterialTheme.colorScheme.primaryContainer
                            "match" -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        },
                    ) {
                        Text(
                            text = session.mode.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelSmall,
                            color = when (session.mode.lowercase()) {
                                "flashcards" -> MaterialTheme.colorScheme.onTertiaryContainer
                                "test" -> MaterialTheme.colorScheme.onPrimaryContainer
                                "match" -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = session.setTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = formatSessionTime(session.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = "${session.correctCount} right • ${session.totalCount - session.correctCount} wrong (${session.totalCount} cards)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        session.scorePercent >= 80 -> MaterialTheme.colorScheme.secondaryContainer
                        session.scorePercent >= 60 -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.errorContainer
                    },
                ) {
                    Text(
                        text = "${session.scorePercent}%",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = when {
                            session.scorePercent >= 80 -> MaterialTheme.colorScheme.onSecondaryContainer
                            session.scorePercent >= 60 -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Delete entry",
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * Calculates current consecutive days streak of study sessions.
 */
private fun calculateStreakDays(sessions: List<StudySessionEntity>): Int {
    if (sessions.isEmpty()) return 0
    val dates = sessions.map {
        Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
    }.toSet()

    val today = LocalDate.now()
    var streak = 0
    var checkDate = if (dates.contains(today)) today else today.minusDays(1)

    while (dates.contains(checkDate)) {
        streak++
        checkDate = checkDate.minusDays(1)
    }
    return streak
}
