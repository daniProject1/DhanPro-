package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firebase.UiState
import com.example.data.model.ActivityLog
import com.example.data.model.NoteItem
import com.example.data.model.Roadmap
import com.example.data.model.TodoItem
import com.example.data.model.TodoPriority
import com.example.ui.components.BentoCard
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DhanProEmptyState
import com.example.ui.components.DhanProErrorBanner
import com.example.ui.components.DhanProFooter
import com.example.ui.components.DhanProLoadingBox
import com.example.ui.components.DhanProPage
import com.example.ui.components.MiniBezierSparkline
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.SegmentedPillBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.dhanProGrainOverlay
import com.example.ui.theme.HeroDarkEnd
import com.example.ui.theme.HeroDarkMid
import com.example.ui.theme.HeroDarkStart
import com.example.ui.theme.LocalDhanProColors
import com.example.ui.theme.SlateDark
import com.example.util.DateHelper
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class ChartPeriod(val label: String) {
    DAILY("Harian"),
    WEEKLY("Mingguan"),
    YEARLY("Tahunan"),
}

private data class ChartBarPoint(
    val label: String,
    val minutes: Int,
)

@Composable
fun DashboardScreen(
    userDisplayName: String,
    isWideScreen: Boolean,
    todosState: UiState<List<TodoItem>>,
    logsState: UiState<List<ActivityLog>>,
    roadmapsState: UiState<List<Roadmap>>,
    notesState: UiState<List<NoteItem>>,
    onToggleTodo: (String, Boolean) -> Unit,
    onAddActivityLog: (title: String, dateKey: String, minutes: Long, category: String) -> Unit,
    onAddTodo: (title: String, dateKey: String, timeSlot: String, category: String, priority: TodoPriority, studyMinutes: Long) -> Unit,
    onNavigate: (DhanProPage) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var selectedPeriod by remember { mutableStateOf(ChartPeriod.DAILY) }

    val todos = (todosState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val roadmaps = (roadmapsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()

    val todayKey = remember { DateHelper.todayKey() }
    val todayTodos = remember(todos, todayKey) { todos.filter { it.dateKey == todayKey } }
    val completedTodosCount = remember(todos) { todos.count { it.completed } }
    val totalTodosCount = todos.size
    val taskRate = if (totalTodosCount == 0) 0 else (completedTodosCount * 100) / totalTodosCount

    val totalStudyMinutes = remember(todos, logs) {
        val todoMins = todos.filter { it.completed }.sumOf { it.studyMinutes }
        val logMins = logs.sumOf { it.minutes }
        todoMins + logMins
    }
    val studyHoursText = remember(totalStudyMinutes) {
        val hrs = totalStudyMinutes / 60
        val rem = totalStudyMinutes % 60
        if (hrs > 0) "${hrs}j ${rem}m" else "${rem}m"
    }

    val avgRoadmapProgress = remember(roadmaps) {
        if (roadmaps.isEmpty()) 0 else roadmaps.sumOf { it.progressPercent } / roadmaps.size
    }

    val isLoading = todosState is UiState.Loading || roadmapsState is UiState.Loading
    val firstError = listOfNotNull(
        (todosState as? UiState.Error)?.message,
        (logsState as? UiState.Error)?.message,
        (roadmapsState as? UiState.Error)?.message,
        (notesState as? UiState.Error)?.message,
    ).firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Atmospheric Executive Hero Banner (Asymmetric Focus Card)
        item(key = "dash_hero", contentType = "hero") {
            HeroCommandBanner(
                userDisplayName = userDisplayName,
                pendingTodayCount = todayTodos.count { !it.completed },
                taskRate = taskRate,
                avgRoadmapProgress = avgRoadmapProgress,
                hasAnyData = totalTodosCount > 0 || roadmaps.isNotEmpty() || notes.isNotEmpty() || logs.isNotEmpty(),
                onQuickAdd = { showQuickAddDialog = true },
                onOpenNotes = { onNavigate(DhanProPage.NOTES) },
            )
        }

        if (firstError != null) {
            item(key = "dash_error", contentType = "error") { DhanProErrorBanner(firstError) }
        }

        if (isLoading && todos.isEmpty() && roadmaps.isEmpty()) {
            item(key = "dash_loading", contentType = "loading") { DhanProLoadingBox() }
        }

        // 2. 2x2 Soft-Tinted Overview Bento Cards with Sparklines & Progress Ring
        item(key = "dash_overview", contentType = "overview") {
            val dailySparkline = remember(todos, logs) {
                buildProductivitySeries(todos, logs, ChartPeriod.DAILY).map { it.minutes.toFloat() }
            }
            val todoSparkline = remember(todos, todayKey) {
                (-4..0).map { offset ->
                    val dk = DateHelper.addDays(todayKey, offset)
                    todos.count { it.dateKey == dk && it.completed }.toFloat()
                }
            }
            val noteSparkline = remember(notes) {
                val base = notes.size.toFloat().coerceAtLeast(1f)
                listOf(base * 0.35f, base * 0.55f, base * 0.45f, base * 0.8f, base)
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionEyebrow(text = "Ringkasan Workspace")
                    StatusPillBadge(
                        text = "${logs.size + completedTodosCount} sesi selesai",
                        textColor = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    )
                }

                if (isWideScreen) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OverviewSparklineTile(
                            value = "${todayTodos.count { !it.completed }}",
                            label = "Hari Ini",
                            subLabel = "$completedTodosCount/$totalTodosCount selesai",
                            tint = MaterialTheme.colorScheme.primary,
                            containerTint = MaterialTheme.colorScheme.primaryContainer,
                            sparkValues = todoSparkline,
                            onClick = { onNavigate(DhanProPage.SCHEDULE) },
                            modifier = Modifier.weight(1f),
                        )
                        OverviewSparklineTile(
                            value = studyHoursText,
                            label = "Fokus Belajar",
                            subLabel = "Total durasi aktif",
                            tint = semantic.warning,
                            containerTint = semantic.warningContainer,
                            sparkValues = dailySparkline,
                            onClick = { onNavigate(DhanProPage.SCHEDULE) },
                            modifier = Modifier.weight(1f),
                        )
                        OverviewRingTile(
                            value = "$avgRoadmapProgress%",
                            label = "Roadmap",
                            subLabel = "${roadmaps.size} peta belajar",
                            progress = avgRoadmapProgress / 100f,
                            ringColor = semantic.success,
                            containerTint = semantic.successContainer,
                            onClick = { onNavigate(DhanProPage.ROADMAP) },
                            modifier = Modifier.weight(1f),
                        )
                        OverviewSparklineTile(
                            value = "${notes.size}",
                            label = "Catatan",
                            subLabel = "${notes.count { it.pinned }} disematkan",
                            tint = semantic.info,
                            containerTint = semantic.infoContainer,
                            sparkValues = noteSparkline,
                            onClick = { onNavigate(DhanProPage.NOTES) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OverviewSparklineTile(
                                value = "${todayTodos.count { !it.completed }}",
                                label = "Hari Ini",
                                subLabel = "$completedTodosCount/$totalTodosCount tugas",
                                tint = MaterialTheme.colorScheme.primary,
                                containerTint = MaterialTheme.colorScheme.primaryContainer,
                                sparkValues = todoSparkline,
                                onClick = { onNavigate(DhanProPage.SCHEDULE) },
                                modifier = Modifier.weight(1f),
                            )
                            OverviewSparklineTile(
                                value = studyHoursText,
                                label = "Fokus Belajar",
                                subLabel = "${logs.size} sesi tercatat",
                                tint = semantic.warning,
                                containerTint = semantic.warningContainer,
                                sparkValues = dailySparkline,
                                onClick = { onNavigate(DhanProPage.SCHEDULE) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OverviewRingTile(
                                value = "$avgRoadmapProgress%",
                                label = "Roadmap",
                                subLabel = "${roadmaps.size} peta aktif",
                                progress = avgRoadmapProgress / 100f,
                                ringColor = semantic.success,
                                containerTint = semantic.successContainer,
                                onClick = { onNavigate(DhanProPage.ROADMAP) },
                                modifier = Modifier.weight(1f),
                            )
                            OverviewSparklineTile(
                                value = "${notes.size}",
                                label = "Catatan",
                                subLabel = "${notes.count { it.pinned }} disematkan",
                                tint = semantic.info,
                                containerTint = semantic.infoContainer,
                                sparkValues = noteSparkline,
                                onClick = { onNavigate(DhanProPage.NOTES) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // 3. Weekly Activity Streak Bento Card
        item(key = "dash_streak", contentType = "streak") {
            WeeklyStreakBentoCard(
                todayKey = todayKey,
                todos = todos,
                logs = logs,
                roadmaps = roadmaps,
                onOpenRoadmap = { onNavigate(DhanProPage.ROADMAP) },
            )
        }

        // 4. Interactive Productivity Chart: Capsule Tracks + Smooth Cubic Bezier + Callout Pill
        item(key = "dash_chart", contentType = "chart") {
            val chartPoints = remember(todos, logs, selectedPeriod) {
                buildProductivitySeries(todos, logs, selectedPeriod)
            }
            ProductivityChartCard(
                period = selectedPeriod,
                points = chartPoints,
                onSelectPeriod = { selectedPeriod = it },
            )
        }

        // 5. Today's Schedule & Active Roadmaps
        item(key = "dash_widgets", contentType = "widgets") {
            if (isWideScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    TodayTasksWidget(
                        todayTodos = todayTodos,
                        onToggleTodo = onToggleTodo,
                        onSeeAll = { onNavigate(DhanProPage.SCHEDULE) },
                        modifier = Modifier.weight(1f),
                    )
                    ActiveRoadmapsWidget(
                        roadmaps = roadmaps,
                        onSeeAll = { onNavigate(DhanProPage.ROADMAP) },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    TodayTasksWidget(
                        todayTodos = todayTodos,
                        onToggleTodo = onToggleTodo,
                        onSeeAll = { onNavigate(DhanProPage.SCHEDULE) },
                    )
                    ActiveRoadmapsWidget(
                        roadmaps = roadmaps,
                        onSeeAll = { onNavigate(DhanProPage.ROADMAP) },
                    )
                }
            }
        }

        // 6. Editorial Page Footer
        item(key = "dash_footer", contentType = "footer") {
            DhanProFooter()
        }
    }

    if (showQuickAddDialog) {
        QuickAddActivityDialog(
            todayKey = todayKey,
            onDismiss = { showQuickAddDialog = false },
            onSubmitStudyLog = { title, minutes, category ->
                showQuickAddDialog = false
                onAddActivityLog(title, todayKey, minutes, category)
            },
            onSubmitTodo = { title, timeSlot, category, priority, minutes ->
                showQuickAddDialog = false
                onAddTodo(title, todayKey, timeSlot, category, priority, minutes)
            },
        )
    }
}

@Composable
private fun HeroCommandBanner(
    userDisplayName: String,
    pendingTodayCount: Int,
    taskRate: Int,
    avgRoadmapProgress: Int,
    hasAnyData: Boolean,
    onQuickAdd: () -> Unit,
    onOpenNotes: () -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val firstName = userDisplayName.substringBefore(" ").ifBlank { "Rekan" }
    val ringColor = semantic.success
    val dateHeader = remember { DateHelper.formatTodayHeader().uppercase() }
    val greeting = remember { DateHelper.greetingForCurrentHour() }

    Surface(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(HeroDarkStart, HeroDarkMid, HeroDarkEnd)
                    )
                )
                .dhanProGrainOverlay(isDark = true, alpha = 0.44f),
        ) {
            // Subtle architectural circles cached via drawWithCache
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val ringStroke = Stroke(width = 1.dp.toPx())
                        val centerPt = Offset(size.width * 0.92f, size.height * 0.15f)
                        val r1 = size.height * 0.85f
                        val r2 = size.height * 0.55f
                        val c1 = Color.White.copy(alpha = 0.06f)
                        val c2 = Color.White.copy(alpha = 0.045f)
                        onDrawBehind {
                            drawCircle(color = c1, radius = r1, center = centerPt, style = ringStroke)
                            drawCircle(color = c2, radius = r2, center = centerPt, style = ringStroke)
                        }
                    },
            )

            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = dateHeader,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            color = Color(0xFFA5B4FC),
                        )
                        Text(
                            text = "$greeting, $firstName",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        val summaryLine = if (!hasAnyData) {
                            "Ruang kerja siap. Catat sesi belajar atau buat tugas perdana."
                        } else {
                            "$pendingTodayCount tugas tersisa hari ini • Progres roadmap $avgRoadmapProgress%"
                        }
                        Text(
                            text = summaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    // Completion Arc Ring (Ref #2 & #5)
                    CircularProgressRing(
                        progress = taskRate / 100f,
                        ringColor = ringColor,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        centerLabel = "$taskRate%",
                        size = 64.dp,
                        strokeWidth = 6.dp,
                        labelColor = Color.White,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onQuickAdd,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = HeroDarkStart,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("dashboard_add_activity_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Aktivitas", fontWeight = FontWeight.SemiBold)
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenNotes),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Description, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Tulis Catatan",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewSparklineTile(
    value: String,
    label: String,
    subLabel: String,
    tint: Color,
    containerTint: Color,
    sparkValues: List<Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    val bgColor = containerTint.copy(alpha = if (semantic.isDark) 0.28f else 0.48f)
    BentoCard(
        modifier = modifier,
        containerColor = bgColor,
        borderColor = tint.copy(alpha = if (semantic.isDark) 0.30f else 0.18f),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                MiniBezierSparkline(
                    values = sparkValues,
                    strokeColor = tint,
                    modifier = Modifier
                        .width(58.dp)
                        .height(30.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = subLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.NorthEast,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun OverviewRingTile(
    value: String,
    label: String,
    subLabel: String,
    progress: Float,
    ringColor: Color,
    containerTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    val bgColor = containerTint.copy(alpha = if (semantic.isDark) 0.28f else 0.48f)
    BentoCard(
        modifier = modifier,
        containerColor = bgColor,
        borderColor = ringColor.copy(alpha = if (semantic.isDark) 0.30f else 0.18f),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                CircularProgressRing(
                    progress = progress,
                    ringColor = ringColor,
                    trackColor = ringColor.copy(alpha = 0.20f),
                    centerLabel = value,
                    size = 40.dp,
                    strokeWidth = 4.dp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = subLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.NorthEast,
                    contentDescription = null,
                    tint = ringColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun WeeklyStreakBentoCard(
    todayKey: String,
    todos: List<TodoItem>,
    logs: List<ActivityLog>,
    roadmaps: List<Roadmap>,
    onOpenRoadmap: () -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val activeDateKeys = remember(todos, logs) {
        buildSet {
            todos.filter { it.completed }.forEach { add(it.dateKey) }
            logs.forEach { add(it.dateKey) }
        }
    }
    val weekDays = remember(todayKey) { DateHelper.weekStripFor(todayKey) }
    val streakCount = remember(activeDateKeys, todayKey) {
        var streak = 0
        var offset = 0
        while (offset > -60) {
            val dk = DateHelper.addDays(todayKey, offset)
            if (dk in activeDateKeys) {
                streak++
                offset--
            } else if (offset == 0) {
                // Allow streak from yesterday if user hasn't logged today yet
                offset--
            } else {
                break
            }
        }
        streak
    }

    BentoCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    SectionEyebrow(text = "Konsistensi Mingguan")
                    Text(
                        text = if (streakCount > 0) "Streak Belajar $streakCount Hari" else "Mulai Streak Belajar Hari Ini",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = semantic.warningContainer,
                    border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.3f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = semantic.warning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${activeDateKeys.size} hari",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = semantic.warning,
                        )
                    }
                }
            }

            // 7 Circular Day Medallions (Ref #3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                weekDays.forEach { (dateKey, dayShort) ->
                    val isActive = dateKey in activeDateKeys
                    val isToday = dateKey == todayKey
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = when {
                                isActive -> semantic.warning
                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                else -> semantic.subtleSurface
                            },
                            border = if (isToday && !isActive) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = "Aktif",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Text(
                                        text = dayShort.take(1).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isToday) MaterialTheme.colorScheme.primary else semantic.mutedText,
                                    )
                                }
                            }
                        }
                        Text(
                            text = dayShort.take(3),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) MaterialTheme.colorScheme.primary else semantic.mutedText,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            if (roadmaps.isNotEmpty()) {
                HorizontalDivider(color = semantic.border.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    roadmaps.take(3).forEach { rm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenRoadmap)
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = rm.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1.1f),
                            )
                            LinearProgressIndicator(
                                progress = { rm.progressPercent / 100f },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = if (rm.progressPercent == 100) semantic.success else MaterialTheme.colorScheme.primary,
                                trackColor = semantic.subtleSurface,
                            )
                            Text(
                                text = "${rm.progressPercent}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.mutedText,
                                modifier = Modifier.width(34.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductivityChartCard(
    period: ChartPeriod,
    points: List<ChartBarPoint>,
    onSelectPeriod: (ChartPeriod) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val density = LocalDensity.current
    var selectedIdx by remember(period, points.size) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
    val primary = MaterialTheme.colorScheme.primary
    val accent = semantic.success
    val gridColor = semantic.border
    val trackColor = semantic.subtleSurface
    val dotCenterColor = MaterialTheme.colorScheme.surface
    val activePoint = points.getOrNull(selectedIdx)
    val totalPeriodMinutes = remember(points) { points.sumOf { it.minutes } }

    BentoCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SectionEyebrow(text = "Statistik Produktivitas")
                    Text(
                        text = if (activePoint != null) {
                            "${activePoint.label} • ${activePoint.minutes} menit"
                        } else {
                            "Belum ada aktivitas"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Total periode: $totalPeriodMinutes menit",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText,
                    )
                }
            }

            SegmentedPillBar(
                options = ChartPeriod.entries,
                selected = period,
                labelFor = { it.label },
                onSelect = onSelectPeriod,
                testTagPrefix = "chart_filter",
                modifier = Modifier.fillMaxWidth(),
            )

            val maxMinutes = remember(points) { (points.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(60) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                ) {
                    val widthPx = with(density) { maxWidth.toPx() }
                    val heightPx = with(density) { maxHeight.toPx() }
                    val topPadPx = with(density) { 30.dp.toPx() }
                    val bottomPadPx = with(density) { 12.dp.toPx() }
                    val chartHPx = (heightPx - topPadPx - bottomPadPx).coerceAtLeast(40f)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val gridStroke = 1.dp.toPx()
                                val gridLineColor = gridColor.copy(alpha = 0.55f)
                                val minBarH = 4.dp.toPx()
                                val activeMinBarH = 8.dp.toPx()
                                val strokeTrend = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                                val selRadius = 5.5.dp.toPx()
                                val dotRadius = 3.5.dp.toPx()
                                val selInnerRadius = 2.3.dp.toPx()
                                val dotInnerRadius = 1.8.dp.toPx()
                                val slotW = if (points.isNotEmpty()) size.width / points.size else 1f
                                val barW = (slotW * 0.42f).coerceAtMost(22.dp.toPx())
                                val cornerR = CornerRadius(barW / 2f, barW / 2f)

                                val bars = points.mapIndexed { idx, pt ->
                                    val ratio = (pt.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
                                    val barH = (chartHPx * ratio).coerceAtLeast(if (pt.minutes > 0) activeMinBarH else minBarH)
                                    val left = slotW * idx + (slotW - barW) / 2f
                                    val top = topPadPx + chartHPx - barH
                                    Triple(left, top, barH)
                                }
                                val pointOffsets = bars.map { (left, top, _) -> Offset(left + barW / 2f, top) }
                                val trendPath = if (pointOffsets.isNotEmpty()) {
                                    Path().apply {
                                        moveTo(pointOffsets.first().x, pointOffsets.first().y)
                                        for (i in 1 until pointOffsets.size) {
                                            val p0 = pointOffsets[i - 1]
                                            val p1 = pointOffsets[i]
                                            val midX = (p0.x + p1.x) / 2f
                                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                        }
                                    }
                                } else null
                                val areaPath = if (trendPath != null) {
                                    Path().apply {
                                        addPath(trendPath)
                                        lineTo(pointOffsets.last().x, topPadPx + chartHPx)
                                        lineTo(pointOffsets.first().x, topPadPx + chartHPx)
                                        close()
                                    }
                                } else null
                                val areaBrush = Brush.verticalGradient(
                                    colors = listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.0f)),
                                )

                                onDrawBehind {
                                    for (i in 0..3) {
                                        val y = topPadPx + (chartHPx / 3f) * i
                                        drawLine(
                                            color = gridLineColor,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = gridStroke,
                                        )
                                    }

                                    if (bars.isNotEmpty()) {
                                        bars.forEachIndexed { idx, (left, top, barH) ->
                                            val isSel = idx == selectedIdx
                                            drawRoundRect(
                                                color = trackColor,
                                                topLeft = Offset(left, topPadPx),
                                                size = Size(barW, chartHPx),
                                                cornerRadius = cornerR,
                                            )
                                            drawRoundRect(
                                                color = if (isSel) primary else primary.copy(alpha = 0.36f),
                                                topLeft = Offset(left, top),
                                                size = Size(barW, barH),
                                                cornerRadius = cornerR,
                                            )
                                        }
                                        if (areaPath != null && trendPath != null) {
                                            drawPath(path = areaPath, brush = areaBrush)
                                            drawPath(path = trendPath, color = accent, style = strokeTrend)
                                        }
                                        pointOffsets.forEachIndexed { idx, offset ->
                                            val isSel = idx == selectedIdx
                                            drawCircle(
                                                color = accent,
                                                radius = if (isSel) selRadius else dotRadius,
                                                center = offset,
                                            )
                                            drawCircle(
                                                color = dotCenterColor,
                                                radius = if (isSel) selInnerRadius else dotInnerRadius,
                                                center = offset,
                                            )
                                        }
                                    }
                                }
                            },
                    )

                    // Floating Dark Callout Pill above selected point (Ref #9)
                    if (points.isNotEmpty() && selectedIdx in points.indices) {
                        val selPoint = points[selectedIdx]
                        val slotW = widthPx / points.size
                        val cx = slotW * selectedIdx + slotW / 2f
                        val ratio = (selPoint.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
                        val barH = (chartHPx * ratio).coerceAtLeast(if (selPoint.minutes > 0) with(density) { 8.dp.toPx() } else with(density) { 4.dp.toPx() })
                        val topY = topPadPx + chartHPx - barH
                        val pillHalfW = with(density) { 24.dp.toPx() }
                        val pillTopOffset = with(density) { 26.dp.toPx() }
                        val clampedX = (cx - pillHalfW).coerceIn(0f, (widthPx - pillHalfW * 2).coerceAtLeast(0f))
                        val clampedY = (topY - pillTopOffset).coerceAtLeast(0f)

                        Surface(
                            shape = CircleShape,
                            color = if (semantic.isDark) MaterialTheme.colorScheme.primary else SlateDark,
                            shadowElevation = 2.dp,
                            modifier = Modifier.offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) },
                        ) {
                            Text(
                                text = "${selPoint.minutes}m",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEachIndexed { idx, pt ->
                        val active = idx == selectedIdx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable { selectedIdx = idx }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = pt.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) MaterialTheme.colorScheme.primary else semantic.mutedText,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayTasksWidget(
    todayTodos: List<TodoItem>,
    onToggleTodo: (String, Boolean) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    BentoCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    SectionEyebrow(text = "Agenda Harian")
                    Text("Jadwal Hari Ini", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onSeeAll) {
                    Text("Semua")
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(15.dp))
                }
            }

            if (todayTodos.isEmpty()) {
                DhanProEmptyState(
                    icon = Icons.Rounded.Schedule,
                    title = "Belum ada jadwal hari ini",
                    subtitle = "Tambahkan tugas atau sesi belajar untuk mulai melacak progres harian Anda.",
                    actionLabel = "Buka Jadwal",
                    onAction = onSeeAll,
                )
            } else {
                todayTodos.take(5).forEachIndexed { idx, todo ->
                    if (idx > 0) {
                        HorizontalDivider(color = semantic.border.copy(alpha = 0.65f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleTodo(todo.id, !todo.completed) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = todo.completed,
                            onCheckedChange = { onToggleTodo(todo.id, it) },
                            colors = CheckboxDefaults.colors(checkedColor = semantic.success),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = todo.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (todo.completed) TextDecoration.LineThrough else null,
                                color = if (todo.completed) semantic.mutedText else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${todo.timeSlot} • ${todo.category}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveRoadmapsWidget(
    roadmaps: List<Roadmap>,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    BentoCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    SectionEyebrow(text = "Jalur Belajar")
                    Text("Learning Roadmap Aktif", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onSeeAll) {
                    Text("Kelola")
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(15.dp))
                }
            }

            if (roadmaps.isEmpty()) {
                DhanProEmptyState(
                    icon = Icons.Rounded.Route,
                    title = "Belum ada roadmap belajar",
                    subtitle = "Susun peta belajar pribadi berdasarkan folder topik Anda.",
                    actionLabel = "Buat Roadmap",
                    onAction = onSeeAll,
                )
            } else {
                roadmaps.take(4).forEachIndexed { idx, rm ->
                    if (idx > 0) {
                        HorizontalDivider(color = semantic.border.copy(alpha = 0.65f))
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onSeeAll)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rm.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${rm.progressPercent}%",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = if (rm.progressPercent == 100) semantic.success else MaterialTheme.colorScheme.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { rm.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = if (rm.progressPercent == 100) semantic.success else MaterialTheme.colorScheme.primary,
                            trackColor = semantic.subtleSurface,
                        )
                        Text(
                            text = "${rm.completedNodeCount}/${rm.nodeCount} topik selesai",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddActivityDialog(
    todayKey: String,
    onDismiss: () -> Unit,
    onSubmitStudyLog: (title: String, minutes: Long, category: String) -> Unit,
    onSubmitTodo: (title: String, timeSlot: String, category: String, priority: TodoPriority, minutes: Long) -> Unit,
) {
    var modeIsStudyLog by remember { mutableStateOf(true) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Belajar") }
    var minutesText by remember { mutableStateOf("45") }
    var timeSlot by remember { mutableStateOf("19:00 - 20:00") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Aktivitas ($todayKey)", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = modeIsStudyLog,
                        onClick = { modeIsStudyLog = true },
                        label = { Text("Catat Sesi Belajar") },
                    )
                    FilterChip(
                        selected = !modeIsStudyLog,
                        onClick = { modeIsStudyLog = false },
                        label = { Text("Jadwal / Tugas") },
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (modeIsStudyLog) "Materi / Aktivitas" else "Nama Tugas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Durasi (menit)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!modeIsStudyLog) {
                    OutlinedTextField(
                        value = timeSlot,
                        onValueChange = { timeSlot = it },
                        label = { Text("Slot Waktu") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = minutesText.toLongOrNull()?.coerceIn(5L, 720L) ?: 30L
                    if (modeIsStudyLog) onSubmitStudyLog(title, mins, category)
                    else onSubmitTodo(title, timeSlot, category, TodoPriority.MEDIUM, mins)
                },
                enabled = title.isNotBlank(),
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

private fun buildProductivitySeries(
    todos: List<TodoItem>,
    logs: List<ActivityLog>,
    period: ChartPeriod,
): List<ChartBarPoint> {
    val minutesByDate = mutableMapOf<String, Int>()
    todos.filter { it.completed }.forEach { todo ->
        minutesByDate[todo.dateKey] = (minutesByDate[todo.dateKey] ?: 0) + todo.studyMinutes.toInt()
    }
    logs.forEach { log ->
        minutesByDate[log.dateKey] = (minutesByDate[log.dateKey] ?: 0) + log.minutes.toInt()
    }

    val idLocale = Locale.forLanguageTag("id-ID")
    return when (period) {
        ChartPeriod.DAILY -> {
            val dayFmt = SimpleDateFormat("EEE", idLocale)
            val today = DateHelper.todayKey()
            (-6..0).map { offset ->
                val dk = DateHelper.addDays(today, offset)
                val cal = DateHelper.parseDateKey(dk)
                val lbl = dayFmt.format(cal.time).replace(".", "")
                ChartBarPoint(lbl, minutesByDate[dk] ?: 0)
            }
        }
        ChartPeriod.WEEKLY -> {
            val today = DateHelper.todayKey()
            (3 downTo 0).map { weekOffset ->
                val startOffset = -(weekOffset * 7 + 6)
                val endOffset = -(weekOffset * 7)
                var sum = 0
                for (d in startOffset..endOffset) {
                    sum += minutesByDate[DateHelper.addDays(today, d)] ?: 0
                }
                val label = if (weekOffset == 0) "Mgg Ini" else "M-$weekOffset"
                ChartBarPoint(label, sum)
            }
        }
        ChartPeriod.YEARLY -> {
            val cal = Calendar.getInstance()
            val curYear = cal.get(Calendar.YEAR)
            val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
            (0..11).map { m ->
                val prefix = String.format(Locale.US, "%04d-%02d", curYear, m + 1)
                val sum = minutesByDate.entries
                    .filter { it.key.startsWith(prefix) }
                    .sumOf { it.value }
                ChartBarPoint(monthNames[m], sum)
            }
        }
    }
}
