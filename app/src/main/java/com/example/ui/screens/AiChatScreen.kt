package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.UiState
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.example.data.model.WorkspaceFolder
import com.example.ui.AiStreamUiState
import com.example.ui.components.BentoCard
import com.example.ui.components.DhanProErrorBanner
import com.example.ui.components.DhanProFooter
import com.example.ui.components.dhanProGlassBorderBrush
import com.example.ui.components.dhanProGlassContainerColor
import com.example.ui.components.dhanProGlassSheen
import com.example.ui.theme.LocalDhanProColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    isWideScreen: Boolean,
    isOnline: Boolean = true,
    sessionsState: UiState<List<ChatSession>>,
    activeSessionId: String?,
    messagesState: UiState<List<ChatMessage>>,
    streamState: AiStreamUiState,
    isConvertingRoadmap: Boolean,
    noteFolders: List<WorkspaceFolder>,
    roadmapFolders: List<WorkspaceFolder>,
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    onSendMessage: (String, List<ChatMessage>) -> Unit,
    onClearError: () -> Unit,
    onSaveToNotes: (replyContent: String, noteTitle: String, folderId: String?) -> Unit,
    onConvertToRoadmap: (replyContent: String, roadmapTitle: String, folderId: String?) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    var inputPrompt by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var saveNoteTarget by remember { mutableStateOf<String?>(null) }
    var convertRoadmapTarget by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(isOnline) {
        if (isOnline && streamState is AiStreamUiState.Error) {
            onClearError()
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }
    LaunchedEffect(streamState is AiStreamUiState.Loading, streamState is AiStreamUiState.Streaming) {
        if (streamState is AiStreamUiState.Loading || streamState is AiStreamUiState.Streaming) {
            listState.scrollToItem(messages.size)
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        if (isWideScreen) {
            Surface(
                modifier = Modifier
                    .width(260.dp)
                    .fillMaxHeight()
                    .dhanProGlassSheen(),
                color = dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.78f else 0.82f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
            ) {
                ChatHistoryList(
                    sessions = sessions,
                    activeSessionId = activeSessionId,
                    onSelectSession = onSelectSession,
                    onNewSession = onNewSession,
                    onDeleteSession = onDeleteSession,
                )
            }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Chat Header
            Surface(
                color = dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.80f else 0.86f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
                modifier = Modifier.dhanProGlassSheen(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column {
                            Text(
                                text = sessions.firstOrNull { it.id == activeSessionId }?.title ?: "AI Assistant (Gemini)",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Rapikan catatan atau buat roadmap otomatis",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!isWideScreen) {
                            IconButton(
                                onClick = { showHistorySheet = true },
                                modifier = Modifier.testTag("chat_history_button"),
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = "Riwayat Chat")
                            }
                        }
                        FilledTonalButton(
                            onClick = onNewSession,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("new_chat_button"),
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Chat Baru")
                        }
                    }
                }
            }

            if (!isOnline) {
                Surface(
                    color = semantic.warningContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = "Offline",
                            tint = semantic.warning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Mode Offline — Riwayat chat tetap tersedia. Hubungkan internet untuk bertanya ke Gemini.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (isConvertingRoadmap) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Menyusun Learning Roadmap dengan Gemini...", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Messages area (transparent so DhanProAmbientBackground + grain texture shine through)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (messages.isEmpty() && streamState is AiStreamUiState.Idle) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.widthIn(max = 520.dp),
                        ) {
                            Spacer(Modifier.height(4.dp))
                            IridescentAiOrb()
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Halo, Mari Produktif",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = semantic.mutedText,
                                )
                                Text(
                                    text = "Ada yang bisa kubantu?",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            // 2-Column Quick Prompt Starter Bento Cards (Ref #2)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    PromptStarterBentoCard(
                                        icon = Icons.Rounded.Route,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                                        title = "Susun Roadmap",
                                        subtitle = "Buat jalur belajar 5 tahap terstruktur.",
                                        onClick = {
                                            inputPrompt = "Buatkan rencana belajar Jetpack Compose dari dasar sampai mahir dalam 5 tahap."
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    PromptStarterBentoCard(
                                        icon = Icons.Rounded.Description,
                                        iconTint = semantic.success,
                                        iconBg = semantic.successContainer,
                                        title = "Rapikan Catatan",
                                        subtitle = "Ubah catatan mentah jadi poin aksi.",
                                        onClick = {
                                            inputPrompt = "Rapikan poin catatan mentah berikut menjadi ringkasan terstruktur dan langkah aksi:"
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    PromptStarterBentoCard(
                                        icon = Icons.Rounded.Schedule,
                                        iconTint = semantic.warning,
                                        iconBg = semantic.warningContainer,
                                        title = "Jadwal Fokus",
                                        subtitle = "Bagi slot waktu belajar harian efektif.",
                                        onClick = {
                                            inputPrompt = "Susun jadwal belajar 2 jam hari ini dengan teknik Pomodoro dan target jelas."
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    PromptStarterBentoCard(
                                        icon = Icons.Rounded.Quiz,
                                        iconTint = semantic.info,
                                        iconBg = semantic.infoContainer,
                                        title = "Latihan Konsep",
                                        subtitle = "Uji pemahaman dengan kuis singkat.",
                                        onClick = {
                                            inputPrompt = "Berikan 5 pertanyaan latihan singkat untuk menguji pemahaman materi saya."
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            DhanProFooter()
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = messages,
                            key = { it.id },
                            contentType = { "chat_bubble" },
                        ) { msg ->
                            val isUser = msg.role == "USER"
                            ChatBubble(
                                isUser = isUser,
                                text = msg.content,
                                onSaveToNotes = if (!isUser) { { saveNoteTarget = msg.content } } else null,
                                onConvertToRoadmap = if (!isUser) { { convertRoadmapTarget = msg.content } } else null,
                            )
                        }

                        if (streamState is AiStreamUiState.Loading) {
                            item(key = "streaming_loading", contentType = "streaming_bubble") {
                                ChatBubble(
                                    isUser = false,
                                    text = "Gemini sedang menyusun jawaban...",
                                    isStreaming = true,
                                    onSaveToNotes = null,
                                    onConvertToRoadmap = null,
                                )
                            }
                        } else if (streamState is AiStreamUiState.Streaming) {
                            item(key = "streaming_partial", contentType = "streaming_bubble") {
                                ChatBubble(
                                    isUser = false,
                                    text = streamState.partialText,
                                    isStreaming = true,
                                    onSaveToNotes = null,
                                    onConvertToRoadmap = null,
                                )
                            }
                        } else if (streamState is AiStreamUiState.Error) {
                            item(key = "stream_error", contentType = "stream_error") {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DhanProErrorBanner(streamState.message)
                                    TextButton(onClick = onClearError) { Text("Tutup") }
                                }
                            }
                        }

                        item(key = "ai_chat_footer", contentType = "footer") {
                            DhanProFooter()
                        }
                    }
                }
            }

            // Input bar
            Surface(
                color = dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.82f else 0.88f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
                modifier = Modifier.dhanProGlassSheen(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = inputPrompt,
                        onValueChange = { inputPrompt = it },
                        placeholder = {
                            Text(
                                if (isOnline) "Tulis catatan mentah atau pertanyaan belajar..."
                                else "Offline — sambungkan internet untuk kirim ke AI"
                            )
                        },
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_chat_input"),
                    )
                    Button(
                        onClick = {
                            val toSend = inputPrompt
                            inputPrompt = ""
                            onSendMessage(toSend, messages)
                        },
                        enabled = inputPrompt.isNotBlank() &&
                            isOnline &&
                            streamState !is AiStreamUiState.Loading &&
                            streamState !is AiStreamUiState.Streaming,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("ai_chat_send_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Kirim")
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Box(modifier = Modifier.height(440.dp)) {
                ChatHistoryList(
                    sessions = sessions,
                    activeSessionId = activeSessionId,
                    onSelectSession = {
                        onSelectSession(it)
                        showHistorySheet = false
                    },
                    onNewSession = {
                        onNewSession()
                        showHistorySheet = false
                    },
                    onDeleteSession = onDeleteSession,
                )
            }
        }
    }

    saveNoteTarget?.let { replyText ->
        SaveAiToNoteDialog(
            folders = noteFolders,
            onDismiss = { saveNoteTarget = null },
            onConfirm = { title, folderId ->
                saveNoteTarget = null
                onSaveToNotes(replyText, title, folderId)
            },
        )
    }

    convertRoadmapTarget?.let { replyText ->
        ConvertAiToRoadmapDialog(
            folders = roadmapFolders,
            onDismiss = { convertRoadmapTarget = null },
            onConfirm = { title, folderId ->
                convertRoadmapTarget = null
                onConvertToRoadmap(replyText, title, folderId)
            },
        )
    }
}

@Composable
private fun ChatHistoryList(
    sessions: List<ChatSession>,
    activeSessionId: String?,
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Riwayat Percakapan", style = MaterialTheme.typography.titleMedium)
            FilledTonalButton(onClick = onNewSession, shape = RoundedCornerShape(10.dp)) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Baru")
            }
        }
        HorizontalDivider(color = semantic.border)
        if (sessions.isEmpty()) {
            Text(
                "Belum ada riwayat chat. Kirim pesan pertama Anda!",
                style = MaterialTheme.typography.bodySmall,
                color = semantic.mutedText,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(
                    items = sessions,
                    key = { it.id },
                    contentType = { "chat_session" },
                ) { session ->
                    val selected = session.id == activeSessionId
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else semantic.subtleSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectSession(session.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = session.lastMessagePreview,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSession(session.id) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus Sesi",
                                    tint = semantic.mutedText,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    isUser: Boolean,
    text: String,
    isStreaming: Boolean = false,
    onSaveToNotes: (() -> Unit)?,
    onConvertToRoadmap: (() -> Unit)?,
) {
    val semantic = LocalDhanProColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary else dhanProGlassContainerColor(),
            contentColor = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp,
            ),
            border = if (isUser) null else BorderStroke(1.dp, dhanProGlassBorderBrush()),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .then(if (isUser) Modifier else Modifier.dhanProGlassSheen(grainAlpha = 0.28f)),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                )
                if (!isUser && !isStreaming && (onSaveToNotes != null || onConvertToRoadmap != null)) {
                    HorizontalDivider(color = semantic.border)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (onSaveToNotes != null) {
                            OutlinedButton(
                                onClick = onSaveToNotes,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_save_to_notes"),
                            ) {
                                Icon(Icons.Rounded.Description, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Simpan ke Notes", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                        if (onConvertToRoadmap != null) {
                            FilledTonalButton(
                                onClick = onConvertToRoadmap,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_convert_to_roadmap"),
                            ) {
                                Icon(Icons.Rounded.Route, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Jadikan Roadmap", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveAiToNoteDialog(
    folders: List<WorkspaceFolder>,
    onDismiss: () -> Unit,
    onConfirm: (title: String, folderId: String?) -> Unit,
) {
    var title by remember { mutableStateOf("Ringkasan AI") }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Simpan Balasan ke Notes", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Catatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (folders.isNotEmpty()) {
                    Text("Folder Notes Tujuan", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedFolderId == null,
                            onClick = { selectedFolderId = null },
                            label = { Text("Tanpa Folder") },
                        )
                        folders.take(3).forEach { f ->
                            FilterChip(
                                selected = selectedFolderId == f.id,
                                onClick = { selectedFolderId = f.id },
                                label = { Text(f.name) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, selectedFolderId) },
                enabled = title.isNotBlank(),
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun ConvertAiToRoadmapDialog(
    folders: List<WorkspaceFolder>,
    onDismiss: () -> Unit,
    onConfirm: (title: String, folderId: String?) -> Unit,
) {
    var title by remember { mutableStateOf("Roadmap Belajar Baru") }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Jadikan Learning Roadmap", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Gemini akan menyusun poin jawaban ini menjadi node-node roadmap baru yang terpisah.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Roadmap Baru") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (folders.isNotEmpty()) {
                    Text("Folder Roadmap Tujuan", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedFolderId == null,
                            onClick = { selectedFolderId = null },
                            label = { Text("Tanpa Folder") },
                        )
                        folders.take(3).forEach { f ->
                            FilterChip(
                                selected = selectedFolderId == f.id,
                                onClick = { selectedFolderId = f.id },
                                label = { Text(f.name) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, selectedFolderId) },
                enabled = title.isNotBlank(),
            ) { Text("Buat Roadmap") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun IridescentAiOrb() {
    val transition = rememberInfiniteTransition(label = "ai_orb")
    val rotationDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_rotation",
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Box(
        modifier = Modifier
            .size(116.dp)
            .graphicsLayer { rotationZ = rotationDeg }
            .drawWithCache {
                val radius = size.minDimension / 2f
                val orbCenter = Offset(size.width / 2f, size.height / 2f)
                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.26f),
                        secondary.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = orbCenter,
                    radius = (radius * 1.12f).coerceAtLeast(1f),
                )
                val sphereBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE0E7FF),
                        Color(0xFF93C5FD),
                        primary.copy(alpha = 0.92f),
                        Color(0xFF312E81),
                    ),
                    center = Offset(orbCenter.x - radius * 0.24f, orbCenter.y - radius * 0.24f),
                    radius = (radius * 1.15f).coerceAtLeast(1f),
                )
                val specularBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFDA4AF).copy(alpha = 0.56f),
                        Color.Transparent,
                    ),
                    center = Offset(orbCenter.x + radius * 0.26f, orbCenter.y + radius * 0.20f),
                    radius = (radius * 0.56f).coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawCircle(brush = glowBrush, radius = radius)
                    drawCircle(brush = sphereBrush, radius = radius * 0.78f)
                    drawCircle(brush = specularBrush, radius = radius * 0.76f)
                }
            },
    )
}

@Composable
private fun PromptStarterBentoCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    BentoCard(
        modifier = modifier,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = iconBg,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.NorthEast,
                    contentDescription = null,
                    tint = semantic.mutedText,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
