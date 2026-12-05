package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.firebase.UiState
import com.example.data.model.Roadmap
import com.example.data.model.TodoItem
import com.example.ui.components.BentoCard
import com.example.ui.components.DhanProEmptyState
import com.example.ui.components.DhanProFooter
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.SegmentedPillBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.LocalDhanProColors
import com.example.util.DateHelper
import java.util.Calendar
import java.util.Locale

private enum class CalendarMode(val label: String) {
    MONTHLY("Bulanan"),
    WEEKLY("Mingguan"),
}

@Composable
fun CalendarScreen(
    todosState: UiState<List<TodoItem>>,
    roadmapsState: UiState<List<Roadmap>>,
    onToggleTodo: (String, Boolean) -> Unit,
    onOpenRoadmap: (String) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val todos = (todosState as? UiState.Success)?.data.orEmpty()
    val roadmaps = (roadmapsState as? UiState.Success)?.data.orEmpty()

    val todayCal = remember { Calendar.getInstance() }
    val todayKey = remember { DateHelper.todayKey() }
    var currentYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var currentMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDateKey by remember { mutableStateOf(todayKey) }
    var mode by remember { mutableStateOf(CalendarMode.MONTHLY) }

    val todosByDate = remember(todos) { todos.groupBy { it.dateKey } }
    val milestonesByDate = remember(roadmaps) {
        roadmaps.filter { !it.targetDate.isNullOrBlank() }.groupBy { it.targetDate!! }
    }

    val monthGridCells = remember(currentYear, currentMonth) {
        buildMonthCells(currentYear, currentMonth)
    }
    val weekDays = remember(selectedDateKey) { DateHelper.weekStripFor(selectedDateKey) }
    val weekDayCells = remember(weekDays) {
        weekDays.map { (dateKey, _) ->
            dateKey to DateHelper.parseDateKey(dateKey).get(Calendar.DAY_OF_MONTH).toString()
        }
    }
    val selectedDateLabel = remember(selectedDateKey) { DateHelper.formatShort(selectedDateKey) }

    val selectedTodos = todosByDate[selectedDateKey].orEmpty()
    val selectedMilestones = milestonesByDate[selectedDateKey].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "calendar_header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    SectionEyebrow(text = "Garis Waktu & Milestone")
                    Text("Kalender", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Jadwal harian & target milestone roadmap Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText,
                    )
                }
                SegmentedPillBar(
                    options = CalendarMode.entries,
                    selected = mode,
                    labelFor = { it.label },
                    onSelect = { mode = it },
                    testTagPrefix = "calendar_mode",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item(key = "calendar_grid_card", contentType = "calendar_grid") {
            BentoCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Header Month/Week navigation
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                if (mode == CalendarMode.MONTHLY) {
                                    if (currentMonth == 0) {
                                        currentMonth = 11
                                        currentYear -= 1
                                    } else currentMonth -= 1
                                } else {
                                    selectedDateKey = DateHelper.addDays(selectedDateKey, -7)
                                }
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Sebelumnya")
                        }
                        Text(
                            text = if (mode == CalendarMode.MONTHLY) {
                                DateHelper.formatMonthYear(currentYear, currentMonth)
                            } else {
                                "Minggu ${DateHelper.formatShort(weekDays.first().first)} - ${DateHelper.formatShort(weekDays.last().first)}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        IconButton(
                            onClick = {
                                if (mode == CalendarMode.MONTHLY) {
                                    if (currentMonth == 11) {
                                        currentMonth = 0
                                        currentYear += 1
                                    } else currentMonth += 1
                                } else {
                                    selectedDateKey = DateHelper.addDays(selectedDateKey, 7)
                                }
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Berikutnya")
                        }
                    }

                    // Day-of-week header
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach { d ->
                            Text(
                                text = d,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (mode == CalendarMode.MONTHLY) {
                        monthGridCells.chunked(7).forEach { weekRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                weekRow.forEach { cell ->
                                    if (cell == null) {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    } else {
                                        val (dayNum, dateKey) = cell
                                        CalendarDayCell(
                                            dayNumber = dayNum.toString(),
                                            isSelected = dateKey == selectedDateKey,
                                            isToday = dateKey == todayKey,
                                            hasTodo = !todosByDate[dateKey].isNullOrEmpty(),
                                            hasMilestone = !milestonesByDate[dateKey].isNullOrEmpty(),
                                            onClick = { selectedDateKey = dateKey },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            weekDayCells.forEach { (dateKey, dayNum) ->
                                CalendarDayCell(
                                    dayNumber = dayNum,
                                    isSelected = dateKey == selectedDateKey,
                                    isToday = dateKey == todayKey,
                                    hasTodo = !todosByDate[dateKey].isNullOrEmpty(),
                                    hasMilestone = !milestonesByDate[dateKey].isNullOrEmpty(),
                                    onClick = { selectedDateKey = dateKey },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // Legend
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(semantic.success))
                            Text("Tugas Harian", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                            Text("Target Milestone Roadmap", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        }
                    }
                }
            }
        }

        item(key = "calendar_agenda_title", contentType = "section_title") {
            Text(
                text = "Agenda $selectedDateLabel",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        if (selectedTodos.isEmpty() && selectedMilestones.isEmpty()) {
            item(key = "calendar_empty", contentType = "empty") {
                DhanProEmptyState(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Belum ada agenda pada tanggal ini",
                    subtitle = "Tugas harian atau target tanggal roadmap akan muncul di sini secara otomatis.",
                )
            }
        } else {
            items(selectedMilestones, key = { "ms_${it.id}" }, contentType = { "milestone" }) { rm ->
                BentoCard(
                    onClick = { onOpenRoadmap(rm.id) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Flag, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rm.title, style = MaterialTheme.typography.titleSmall)
                            Text("Milestone Learning Roadmap • ${rm.progressPercent}%", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        }
                        StatusPillBadge(
                            text = "Milestone",
                            textColor = MaterialTheme.colorScheme.primary,
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                    }
                }
            }

            items(selectedTodos, key = { "td_${it.id}" }, contentType = { "todo" }) { todo ->
                BentoCard(
                    onClick = { onToggleTodo(todo.id, !todo.completed) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            color = if (todo.completed) semantic.successContainer else semantic.infoContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (todo.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (todo.completed) "Selesai" else "Belum selesai",
                                    tint = if (todo.completed) semantic.success else semantic.info,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "To-Do • ${todo.category}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                            )
                            Text(
                                text = todo.title,
                                style = MaterialTheme.typography.titleSmall,
                                textDecoration = if (todo.completed) TextDecoration.LineThrough else null,
                                color = if (todo.completed) semantic.mutedText else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(todo.timeSlot, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        }
                        StatusPillBadge(
                            text = if (todo.completed) "Selesai" else todo.priorityEnum.label,
                            textColor = if (todo.completed) semantic.success else semantic.info,
                            backgroundColor = if (todo.completed) semantic.successContainer else semantic.infoContainer,
                        )
                    }
                }
            }
        }

        item(key = "calendar_footer", contentType = "footer") {
            DhanProFooter()
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: String,
    isSelected: Boolean,
    isToday: Boolean,
    hasTodo: Boolean,
    hasMilestone: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    Column(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(2.dp)
            .testTag("calendar_day_$dayNumber"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                isToday -> MaterialTheme.colorScheme.primaryContainer
                else -> Color.Transparent
            },
            border = if (isToday && !isSelected) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier.size(30.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = dayNumber,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.height(5.dp),
        ) {
            if (hasTodo) {
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(semantic.success)
                )
            }
            if (hasMilestone) {
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

private fun buildMonthCells(year: Int, monthZeroBased: Int): List<Pair<Int, String>?> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    val leadingEmpty = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    val cells = mutableListOf<Pair<Int, String>?>()
    repeat(leadingEmpty) { cells.add(null) }
    for (day in 1..daysInMonth) {
        val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day)
        cells.add(day to dateKey)
    }
    while (cells.size % 7 != 0) {
        cells.add(null)
    }
    return cells
}
