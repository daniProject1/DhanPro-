package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.notifications.DhanProReminderManager
import com.example.data.firebase.UiState
import com.example.data.model.TodoItem
import com.example.data.model.TodoPriority
import com.example.ui.components.BentoCard
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DhanProEmptyState
import com.example.ui.components.DhanProErrorBanner
import com.example.ui.components.DhanProFooter
import com.example.ui.components.DhanProLoadingBox
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.dhanProGrainOverlay
import com.example.ui.theme.HeroDarkEnd
import com.example.ui.theme.HeroDarkMid
import com.example.ui.theme.HeroDarkStart
import com.example.ui.theme.LocalDhanProColors
import com.example.util.DateHelper
import java.util.Calendar

@Composable
fun ScheduleScreen(
    todosState: UiState<List<TodoItem>>,
    reminderTodoIds: Set<String>,
    onCreateTodo: (
        title: String,
        dateKey: String,
        timeSlot: String,
        category: String,
        priority: TodoPriority,
        deadlineDate: String?,
        studyMinutes: Long,
        enableReminder: Boolean,
    ) -> Unit,
    onToggleTodo: (String, Boolean) -> Unit,
    onToggleTodoReminder: (TodoItem, Boolean) -> Unit,
    onOpenReminderSettings: () -> Unit,
    onDeleteTodo: (String) -> Unit,
) {
    val context = LocalContext.current
    val semantic = LocalDhanProColors.current
    var selectedDateKey by remember { mutableStateOf(DateHelper.todayKey()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingPermissionTodo by remember { mutableStateOf<TodoItem?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingPermissionTodo
        pendingPermissionTodo = null
        if (granted && target != null) {
            onToggleTodoReminder(target, true)
        } else if (!granted) {
            Toast.makeText(context, "Izin notifikasi diperlukan untuk pengingat tugas.", Toast.LENGTH_SHORT).show()
        }
    }

    val todayKey = remember { DateHelper.todayKey() }
    val todos = (todosState as? UiState.Success)?.data.orEmpty()
    val weekDays = remember(selectedDateKey) { DateHelper.weekStripFor(selectedDateKey) }
    val weekDayCells = remember(weekDays) {
        weekDays.map { (dateKey, dayShort) ->
            Triple(
                dateKey,
                dayShort,
                DateHelper.parseDateKey(dateKey).get(Calendar.DAY_OF_MONTH).toString(),
            )
        }
    }
    val pendingDatesSet = remember(todos) {
        todos.asSequence().filter { !it.completed }.map { it.dateKey }.toHashSet()
    }
    val dayTodos = remember(todos, selectedDateKey) {
        todos.filter { it.dateKey == selectedDateKey }
    }
    val activeDateLabel = remember(selectedDateKey) { DateHelper.formatShort(selectedDateKey) }
    val doneToday = remember(dayTodos) { dayTodos.count { it.completed } }
    val dayRate = if (dayTodos.isEmpty()) 0 else (doneToday * 100) / dayTodos.size
    val firstActiveIdx = remember(dayTodos) { dayTodos.indexOfFirst { !it.completed } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "schedule_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    SectionEyebrow(text = "Perencanaan Harian")
                    Text("Jadwal & To-Do", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Tanggal aktif: $activeDateLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onOpenReminderSettings,
                        modifier = Modifier.testTag("schedule_reminder_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Atur Pengingat",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_todo_button"),
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tambah Tugas")
                    }
                }
            }
        }

        // Editorial Dark/Indigo Week Header + Completion Ring + Tactile Grain
        item(key = "schedule_week_hero", contentType = "week_hero") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(colors = listOf(HeroDarkStart, HeroDarkMid, HeroDarkEnd)))
                        .dhanProGrainOverlay(isDark = true, alpha = 0.42f)
                        .padding(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = activeDateLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "$doneToday dari ${dayTodos.size} tugas selesai",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                            }
                            CircularProgressRing(
                                progress = dayRate / 100f,
                                ringColor = semantic.success,
                                trackColor = Color.White.copy(alpha = 0.16f),
                                centerLabel = "$dayRate%",
                                size = 48.dp,
                                strokeWidth = 4.5.dp,
                                labelColor = Color.White,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { selectedDateKey = DateHelper.addDays(selectedDateKey, -7) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Minggu Sebelumnya",
                                    tint = Color.White,
                                )
                            }
                            TextButton(onClick = { selectedDateKey = todayKey }) {
                                Text("Minggu Ini", style = MaterialTheme.typography.labelLarge, color = Color(0xFFA5B4FC))
                            }
                            IconButton(
                                onClick = { selectedDateKey = DateHelper.addDays(selectedDateKey, 7) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Minggu Berikutnya",
                                    tint = Color.White,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            weekDayCells.forEach { (dateKey, dayShort, dayNum) ->
                                val isSelected = dateKey == selectedDateKey
                                val hasPending = dateKey in pendingDatesSet

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.08f),
                                    border = if (isSelected) BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { selectedDateKey = dateKey }
                                        .testTag("week_day_$dateKey"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = dayShort,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.65f),
                                        )
                                        Text(
                                            text = dayNum,
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        hasPending && isSelected -> Color.White
                                                        hasPending -> semantic.warning
                                                        else -> Color.Transparent
                                                    }
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val err = (todosState as? UiState.Error)?.message
        if (err != null) {
            item(key = "schedule_error", contentType = "error") { DhanProErrorBanner(err) }
        }

        if (todosState is UiState.Loading && todos.isEmpty()) {
            item(key = "schedule_loading", contentType = "loading") { DhanProLoadingBox() }
        } else if (dayTodos.isEmpty()) {
            item(key = "schedule_empty", contentType = "empty") {
                DhanProEmptyState(
                    icon = Icons.Rounded.CheckCircle,
                    title = "Tidak ada jadwal untuk $activeDateLabel",
                    subtitle = "Tambahkan slot waktu belajar atau daftar tugas harian Anda.",
                    actionLabel = "+ Tambah Jadwal",
                    onAction = { showAddDialog = true },
                )
            }
        } else {
            itemsIndexed(
                items = dayTodos,
                key = { _, it -> it.id },
                contentType = { _, _ -> "todo_timeline_row" },
            ) { index, todo ->
                val priority = todo.priorityEnum
                val isHighlighted = index == firstActiveIdx
                val isLast = index == dayTodos.lastIndex
                val (pColor, pBg) = when (priority) {
                    TodoPriority.HIGH -> MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.errorContainer
                    TodoPriority.MEDIUM -> semantic.warning to semantic.warningContainer
                    TodoPriority.LOW -> semantic.success to semantic.successContainer
                }
                val countdown = remember(todo.deadlineDate, todayKey) {
                    DateHelper.formatCountdownBadge(todo.deadlineDate, todayKey)
                }
                val timeStart = remember(todo.timeSlot) {
                    todo.timeSlot.substringBefore("-").trim().ifBlank { todo.timeSlot }
                }
                val railColor = if (todo.completed) semantic.success.copy(alpha = 0.45f) else semantic.border

                // Single-pass Vertical Timeline Stepper Row (drawBehind rail avoids IntrinsicSize.Min double-measure)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            if (!isLast) {
                                val railX = 12.dp.toPx()
                                val startY = 34.dp.toPx()
                                val endY = size.height + 14.dp.toPx()
                                if (endY > startY) {
                                    drawLine(
                                        color = railColor,
                                        start = Offset(railX, startY),
                                        end = Offset(railX, endY),
                                        strokeWidth = 2.dp.toPx(),
                                    )
                                }
                            }
                        },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Left Timeline Stepper Node (o--◎--o)
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .width(24.dp)
                            .padding(top = 14.dp),
                    ) {
                        when {
                            todo.completed -> {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(semantic.success),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                            isHighlighted -> {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(2.dp, semantic.border, CircleShape),
                                )
                            }
                        }
                    }

                    // Right Timeline Task Card
                    val cardBg = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                    val cardTextColor = if (isHighlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    val cardSubtleColor = if (isHighlighted) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else semantic.mutedText

                    BentoCard(
                        containerColor = cardBg,
                        borderColor = if (isHighlighted) MaterialTheme.colorScheme.primary else semantic.border,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("todo_card_${todo.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = todo.completed,
                                onCheckedChange = { onToggleTodo(todo.id, it) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = semantic.success,
                                    uncheckedColor = if (isHighlighted) MaterialTheme.colorScheme.onPrimary else semantic.mutedText,
                                    checkmarkColor = Color.White,
                                ),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = todo.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = if (todo.completed) TextDecoration.LineThrough else null,
                                        color = if (todo.completed) semantic.mutedText else cardTextColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = timeStart,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = cardSubtleColor,
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        color = if (isHighlighted) Color.White.copy(alpha = 0.16f) else semantic.subtleSurface,
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(Icons.Rounded.Schedule, null, tint = cardSubtleColor, modifier = Modifier.size(12.dp))
                                            Text(todo.timeSlot, style = MaterialTheme.typography.labelSmall, color = cardSubtleColor)
                                        }
                                    }
                                    StatusPillBadge(
                                        text = todo.category,
                                        textColor = if (isHighlighted) Color.White else MaterialTheme.colorScheme.primary,
                                        backgroundColor = if (isHighlighted) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer,
                                    )
                                    if (!isHighlighted) {
                                        StatusPillBadge(text = priority.label, textColor = pColor, backgroundColor = pBg)
                                    }
                                    if (countdown != null && !todo.completed) {
                                        StatusPillBadge(
                                            text = countdown,
                                            textColor = if (isHighlighted) Color.White else semantic.warning,
                                            backgroundColor = if (isHighlighted) Color.White.copy(alpha = 0.18f) else semantic.warningContainer,
                                        )
                                    }
                                }
                            }
                            if (!todo.completed) {
                                val hasReminder = todo.id in reminderTodoIds
                                IconButton(
                                    onClick = {
                                        if (!hasReminder &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !DhanProReminderManager.canPostNotifications(context)
                                        ) {
                                            pendingPermissionTodo = todo
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            onToggleTodoReminder(todo, !hasReminder)
                                        }
                                    },
                                    modifier = Modifier.testTag("todo_reminder_toggle_${todo.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (hasReminder) Icons.Rounded.NotificationsActive else Icons.Outlined.Notifications,
                                        contentDescription = if (hasReminder) "Matikan Pengingat" else "Aktifkan Pengingat",
                                        tint = when {
                                            isHighlighted -> MaterialTheme.colorScheme.onPrimary
                                            hasReminder -> MaterialTheme.colorScheme.primary
                                            else -> semantic.mutedText
                                        },
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteTodo(todo.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus",
                                    tint = if (isHighlighted) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else semantic.mutedText,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "schedule_footer", contentType = "footer") {
            DhanProFooter()
        }
    }

    if (showAddDialog) {
        AddTodoDialog(
            defaultDateKey = selectedDateKey,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, timeSlot, category, priority, deadline, mins, enableReminder ->
                showAddDialog = false
                onCreateTodo(title, selectedDateKey, timeSlot, category, priority, deadline, mins, enableReminder)
            },
        )
    }
}

@Composable
private fun AddTodoDialog(
    defaultDateKey: String,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        timeSlot: String,
        category: String,
        priority: TodoPriority,
        deadline: String?,
        minutes: Long,
        enableReminder: Boolean,
    ) -> Unit,
) {
    val context = LocalContext.current
    val semantic = LocalDhanProColors.current
    var title by remember { mutableStateOf("") }
    var timeSlot by remember { mutableStateOf("09:00 - 10:30") }
    var category by remember { mutableStateOf("Belajar") }
    var priority by remember { mutableStateOf(TodoPriority.MEDIUM) }
    var deadlineDate by remember { mutableStateOf("") }
    var minutesText by remember { mutableStateOf("45") }
    var enableReminder by remember { mutableStateOf(false) }

    val dialogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            enableReminder = true
        } else {
            Toast.makeText(context, "Izin notifikasi ditolak.", Toast.LENGTH_SHORT).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Jadwal Baru ($defaultDateKey)", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Tugas / Jadwal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = timeSlot,
                        onValueChange = { timeSlot = it },
                        label = { Text("Slot Waktu") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Menit") },
                        singleLine = true,
                        modifier = Modifier.width(96.dp),
                    )
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = deadlineDate,
                    onValueChange = { deadlineDate = it },
                    label = { Text("Deadline (opsional, yyyy-MM-dd)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Prioritas", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TodoPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) },
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Aktifkan Pengingat Notifikasi", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Ingatkan 15 menit sebelum jadwal mulai.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                            )
                        }
                        Switch(
                            checked = enableReminder,
                            onCheckedChange = { checked ->
                                if (checked &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !DhanProReminderManager.canPostNotifications(context)
                                ) {
                                    dialogPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    enableReminder = checked
                                }
                            },
                            modifier = Modifier.testTag("add_todo_reminder_switch"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = minutesText.toLongOrNull()?.coerceIn(0L, 1440L) ?: 30L
                    onConfirm(
                        title,
                        timeSlot,
                        category,
                        priority,
                        deadlineDate.takeIf { it.isNotBlank() },
                        mins,
                        enableReminder,
                    )
                },
                enabled = title.isNotBlank(),
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
