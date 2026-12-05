package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.firebase.UiState
import com.example.data.model.ChecklistEntry
import com.example.data.model.FolderModule
import com.example.data.model.NoteItem
import com.example.data.model.NotePaperColor
import com.example.data.model.WorkspaceFolder
import com.example.ui.components.BentoCard
import com.example.ui.components.DhanProEmptyState
import com.example.ui.components.DhanProErrorBanner
import com.example.ui.components.DhanProFooter
import com.example.ui.components.DhanProLoadingBox
import com.example.ui.components.FolderManagerBar
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.DarkNotePaperCream
import com.example.ui.theme.DarkNotePaperIndigo
import com.example.ui.theme.DarkNotePaperMint
import com.example.ui.theme.DarkNotePaperRose
import com.example.ui.theme.DarkNotePaperSky
import com.example.ui.theme.DarkNotePaperWhite
import com.example.ui.theme.LocalDhanProColors
import com.example.ui.theme.NotePaperCream
import com.example.ui.theme.NotePaperIndigo
import com.example.ui.theme.NotePaperMint
import com.example.ui.theme.NotePaperRose
import com.example.ui.theme.NotePaperSky
import com.example.ui.theme.NotePaperWhite
import kotlinx.coroutines.launch
import java.io.File

private fun paperColorToCompose(color: NotePaperColor, isDark: Boolean): Color {
    return if (isDark) {
        when (color) {
            NotePaperColor.WHITE -> DarkNotePaperWhite
            NotePaperColor.CREAM -> DarkNotePaperCream
            NotePaperColor.MINT -> DarkNotePaperMint
            NotePaperColor.INDIGO -> DarkNotePaperIndigo
            NotePaperColor.SKY -> DarkNotePaperSky
            NotePaperColor.ROSE -> DarkNotePaperRose
        }
    } else {
        when (color) {
            NotePaperColor.WHITE -> NotePaperWhite
            NotePaperColor.CREAM -> NotePaperCream
            NotePaperColor.MINT -> NotePaperMint
            NotePaperColor.INDIGO -> NotePaperIndigo
            NotePaperColor.SKY -> NotePaperSky
            NotePaperColor.ROSE -> NotePaperRose
        }
    }
}

@Composable
fun NotesScreen(
    foldersState: UiState<List<WorkspaceFolder>>,
    notesState: UiState<List<NoteItem>>,
    onCreateFolder: (String, String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onSaveNote: (
        existingNoteId: String?,
        title: String,
        content: String,
        folderId: String?,
        category: String,
        paperColor: NotePaperColor,
        pinned: Boolean,
        checklist: List<String>,
        imagePaths: List<String>,
    ) -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onToggleChecklist: (NoteItem, Int) -> Unit,
    onMoveNote: (String, String?) -> Unit,
    onDeleteNote: (String) -> Unit,
    persistPhoto: suspend (android.content.Context, android.net.Uri) -> String?,
) {
    val semantic = LocalDhanProColors.current
    val folders = (foldersState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()

    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    var readerNoteId by remember { mutableStateOf<String?>(null) }
    var editorNote by remember { mutableStateOf<NoteItem?>(null) }
    var isEditorOpen by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf<NoteItem?>(null) }

    val categories = remember(notes) {
        notes.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val countsByFolder = remember(notes) { notes.groupingBy { it.folderId }.eachCount() }
    val folderNamesById = remember(folders) { folders.associate { it.id to it.name } }

    val filteredNotes = remember(notes, selectedFolderId, searchQuery, selectedCategory) {
        notes.filter { note ->
            val matchFolder = selectedFolderId == null || note.folderId == selectedFolderId
            val matchCat = selectedCategory == null || note.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val matchSearch = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.content.lowercase().contains(q) ||
                note.category.lowercase().contains(q)
            matchFolder && matchCat && matchSearch
        }
    }

    val pinnedNotes = remember(filteredNotes) { filteredNotes.filter { it.pinned } }
    val regularNotes = remember(filteredNotes) { filteredNotes.filter { !it.pinned } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "notes_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    SectionEyebrow(text = "Buku Catatan Digital")
                    Text("Notes", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Catatan pribadi dengan folder, checklist & lampiran foto.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        editorNote = null
                        isEditorOpen = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("create_note_button"),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tulis Catatan")
                }
            }
        }

        item(key = "notes_folders", contentType = "folders") {
            FolderManagerBar(
                module = FolderModule.NOTE,
                folders = folders,
                selectedFolderId = selectedFolderId,
                totalItemCount = notes.size,
                itemCountByFolder = countsByFolder,
                onSelectFolder = { selectedFolderId = it },
                onCreateFolder = onCreateFolder,
                onRenameFolder = onRenameFolder,
                onDeleteFolder = onDeleteFolder,
            )
        }

        item(key = "notes_search", contentType = "search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Cari") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Bersihkan")
                        }
                    }
                },
                placeholder = { Text("Cari judul atau isi catatan...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notes_search_input"),
            )
        }

        if (categories.isNotEmpty()) {
            item(key = "notes_categories", contentType = "categories") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "cat_all") {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("Semua Kategori") },
                            shape = RoundedCornerShape(50),
                        )
                    }
                    items(categories, key = { it }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat) },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }
            }
        }

        val err = (notesState as? UiState.Error)?.message ?: (foldersState as? UiState.Error)?.message
        if (err != null) {
            item(key = "notes_error", contentType = "error") { DhanProErrorBanner(err) }
        }

        if (notesState is UiState.Loading && notes.isEmpty()) {
            item(key = "notes_loading", contentType = "loading") { DhanProLoadingBox() }
        } else if (filteredNotes.isEmpty()) {
            item(key = "notes_empty", contentType = "empty") {
                DhanProEmptyState(
                    icon = Icons.Rounded.Description,
                    title = if (notes.isEmpty()) "Belum ada catatan pribadi" else "Tidak ada catatan yang cocok",
                    subtitle = "Buat catatan baru dengan ruang tulis yang lega, checklist, dan lampiran foto.",
                    actionLabel = "+ Tulis Catatan Baru",
                    onAction = {
                        editorNote = null
                        isEditorOpen = true
                    },
                )
            }
        } else {
            if (pinnedNotes.isNotEmpty()) {
                item(key = "notes_pinned_header", contentType = "section_title") {
                    Text(
                        text = "Disematkan",
                        style = MaterialTheme.typography.titleSmall,
                        color = semantic.mutedText,
                    )
                }
                items(
                    items = pinnedNotes,
                    key = { "pin_${it.id}" },
                    contentType = { "note_card" },
                ) { note ->
                    NoteNotebookCard(
                        note = note,
                        folderName = folderNamesById[note.folderId],
                        onClick = { readerNoteId = note.id },
                        onTogglePin = { onTogglePin(note.id, !note.pinned) },
                        onMove = { moveTarget = note },
                        onDelete = { onDeleteNote(note.id) },
                    )
                }
            }

            if (regularNotes.isNotEmpty()) {
                if (pinnedNotes.isNotEmpty()) {
                    item(key = "notes_regular_header", contentType = "section_title") {
                        Text(
                            text = "Semua Catatan",
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.mutedText,
                        )
                    }
                }
                items(
                    items = regularNotes,
                    key = { it.id },
                    contentType = { "note_card" },
                ) { note ->
                    NoteNotebookCard(
                        note = note,
                        folderName = folderNamesById[note.folderId],
                        onClick = { readerNoteId = note.id },
                        onTogglePin = { onTogglePin(note.id, !note.pinned) },
                        onMove = { moveTarget = note },
                        onDelete = { onDeleteNote(note.id) },
                    )
                }
            }
        }

        item(key = "notes_footer", contentType = "footer") {
            DhanProFooter()
        }
    }

    val readerNote = notes.firstOrNull { it.id == readerNoteId }
    if (readerNote != null) {
        FullNoteReaderDialog(
            note = readerNote,
            folderName = folderNamesById[readerNote.folderId],
            onDismiss = { readerNoteId = null },
            onEdit = {
                readerNoteId = null
                editorNote = readerNote
                isEditorOpen = true
            },
            onTogglePin = { onTogglePin(readerNote.id, !readerNote.pinned) },
            onToggleChecklist = { idx -> onToggleChecklist(readerNote, idx) },
        )
    }

    if (isEditorOpen) {
        ExpandedNoteEditorDialog(
            existingNote = editorNote,
            folders = folders,
            defaultFolderId = editorNote?.folderId ?: selectedFolderId,
            persistPhoto = persistPhoto,
            onDismiss = { isEditorOpen = false },
            onSave = { title, content, folderId, category, paperColor, pinned, checklist, images ->
                isEditorOpen = false
                onSaveNote(editorNote?.id, title, content, folderId, category, paperColor, pinned, checklist, images)
            },
        )
    }

    moveTarget?.let { target ->
        MoveToFolderDialog(
            title = "Pindahkan '${target.title}'",
            folders = folders,
            currentFolderId = target.folderId,
            onDismiss = { moveTarget = null },
            onConfirm = { newFolderId ->
                moveTarget = null
                onMoveNote(target.id, newFolderId)
            },
        )
    }
}

@Composable
private fun NoteNotebookCard(
    note: NoteItem,
    folderName: String?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val paperBg = paperColorToCompose(note.paperColorEnum, semantic.isDark)
    var menuExpanded by remember { mutableStateOf(false) }

    BentoCard(
        containerColor = paperBg,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    StatusPillBadge(
                        text = note.category.ifBlank { "Umum" },
                        textColor = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    )
                    if (!folderName.isNullOrBlank()) {
                        Surface(
                            color = semantic.subtleSurface,
                            shape = RoundedCornerShape(50),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Folder, null, tint = semantic.mutedText, modifier = Modifier.size(12.dp))
                                Text(folderName, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.pinned) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Disematkan",
                            tint = semantic.warning,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi Catatan", tint = semantic.mutedText)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(if (note.pinned) "Lepas Pin" else "Sematkan di Atas") },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                onClick = {
                                    menuExpanded = false
                                    onTogglePin()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Pindahkan ke Folder") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null) },
                                onClick = {
                                    menuExpanded = false
                                    onMove()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus Catatan", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }

            Text(
                text = note.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (note.content.isNotBlank()) {
                HorizontalDivider(color = semantic.border.copy(alpha = 0.7f))
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (note.checklist.isNotEmpty()) {
                val done = note.checklist.count { ChecklistEntry.decode(it).checked }
                Text(
                    text = "Checklist: $done/${note.checklist.size} selesai",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.success,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (note.imagePaths.isNotEmpty()) {
                val context = LocalContext.current
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(note.imagePaths, key = { idx, path -> "${idx}_$path" }) { _, path ->
                        val thumbRequest = remember(path, context) {
                            ImageRequest.Builder(context)
                                .data(File(path))
                                .size(240)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = thumbRequest,
                            contentDescription = "Foto lampiran",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, semantic.border, RoundedCornerShape(10.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullNoteReaderDialog(
    note: NoteItem,
    folderName: String?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleChecklist: (Int) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val paperBg = paperColorToCompose(note.paperColorEnum, semantic.isDark)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(paperBg)
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = paperBg,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Tutup",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = onTogglePin) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Pin",
                                tint = if (note.pinned) semantic.warning else semantic.mutedText,
                            )
                        }
                        Button(
                            onClick = onEdit,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("reader_edit_note_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Catatan")
                        }
                    }
                }

                HorizontalDivider(color = semantic.border)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPillBadge(
                            text = note.category.ifBlank { "Umum" },
                            textColor = MaterialTheme.colorScheme.primary,
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                        if (!folderName.isNullOrBlank()) {
                            StatusPillBadge(
                                text = "Folder: $folderName",
                                textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                backgroundColor = semantic.subtleSurface,
                            )
                        }
                    }

                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    if (note.content.isNotBlank()) {
                        Text(
                            text = note.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        )
                    }

                    if (note.checklist.isNotEmpty()) {
                        HorizontalDivider(color = semantic.border)
                        Text("Checklist", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        note.checklist.forEachIndexed { idx, raw ->
                            val item = ChecklistEntry.decode(raw)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleChecklist(idx) }
                                    .padding(vertical = 4.dp),
                            ) {
                                Checkbox(checked = item.checked, onCheckedChange = { onToggleChecklist(idx) })
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                                    color = if (item.checked) semantic.mutedText else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    if (note.imagePaths.isNotEmpty()) {
                        HorizontalDivider(color = semantic.border)
                        Text("Lampiran Foto", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        note.imagePaths.forEach { path ->
                            AsyncImage(
                                model = File(path),
                                contentDescription = "Foto Catatan",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, semantic.border, RoundedCornerShape(14.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedNoteEditorDialog(
    existingNote: NoteItem?,
    folders: List<WorkspaceFolder>,
    defaultFolderId: String?,
    persistPhoto: suspend (android.content.Context, android.net.Uri) -> String?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        content: String,
        folderId: String?,
        category: String,
        paperColor: NotePaperColor,
        pinned: Boolean,
        checklist: List<String>,
        imagePaths: List<String>,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalDhanProColors.current

    var title by remember(existingNote?.id) { mutableStateOf(existingNote?.title.orEmpty()) }
    var content by remember(existingNote?.id) { mutableStateOf(existingNote?.content.orEmpty()) }
    var folderId by remember(existingNote?.id, defaultFolderId) { mutableStateOf(defaultFolderId) }
    var category by remember(existingNote?.id) { mutableStateOf(existingNote?.category ?: "Pribadi") }
    var paperColor by remember(existingNote?.id) { mutableStateOf(existingNote?.paperColorEnum ?: NotePaperColor.WHITE) }
    var pinned by remember(existingNote?.id) { mutableStateOf(existingNote?.pinned ?: false) }

    val checklist = remember(existingNote?.id) {
        mutableStateListOf<ChecklistEntry>().apply {
            addAll(existingNote?.checklist.orEmpty().map { ChecklistEntry.decode(it) })
        }
    }
    var newCheckText by remember(existingNote?.id) { mutableStateOf("") }
    val imagePaths = remember(existingNote?.id) {
        mutableStateListOf<String>().apply { addAll(existingNote?.imagePaths.orEmpty()) }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        scope.launch {
            uris.forEach { uri ->
                if (imagePaths.size < 8) {
                    val savedPath = persistPhoto(context, uri)
                    if (savedPath != null) imagePaths.add(savedPath)
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.border),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss) { Text("Batal") }
                        Text(
                            text = if (existingNote == null) "Catatan Baru" else "Edit Catatan",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Button(
                            onClick = {
                                onSave(
                                    title,
                                    content,
                                    folderId,
                                    category,
                                    paperColor,
                                    pinned,
                                    checklist.map { it.encode() },
                                    imagePaths.toList(),
                                )
                            },
                            enabled = title.isNotBlank() || content.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("save_note_button"),
                        ) {
                            Text("Simpan")
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul Catatan") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text("Kategori") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = pinned,
                            onClick = { pinned = !pinned },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Sematkan") },
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    if (folders.isNotEmpty()) {
                        Text("Folder Catatan", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = folderId == null,
                                    onClick = { folderId = null },
                                    label = { Text("Tanpa Folder") },
                                )
                            }
                            items(folders, key = { it.id }) { f ->
                                FilterChip(
                                    selected = folderId == f.id,
                                    onClick = { folderId = f.id },
                                    label = { Text(f.name) },
                                )
                            }
                        }
                    }

                    // Paper color picker
                    Text("Warna Kertas", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NotePaperColor.entries.forEach { pc ->
                            val bg = paperColorToCompose(pc, semantic.isDark)
                            val active = pc == paperColor
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(
                                        width = if (active) 2.5.dp else 1.dp,
                                        color = if (active) MaterialTheme.colorScheme.primary else semantic.border,
                                        shape = CircleShape,
                                    )
                                    .clickable { paperColor = pc }
                            )
                        }
                    }

                    // Large comfortable writing editor (min 340.dp)
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Isi Catatan (Area Tulis Luas)") },
                        placeholder = { Text("Tulis catatan panjang, jurnal, atau dokumen pribadi Anda di sini...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 340.dp)
                            .testTag("note_content_input"),
                    )

                    // Photo Picker section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Lampiran Foto (${imagePaths.size}/8)", style = MaterialTheme.typography.labelLarge)
                        FilledTonalButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tambah Foto")
                        }
                    }

                    if (imagePaths.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(imagePaths, key = { idx, path -> "${idx}_$path" }) { idx, path ->
                                val previewRequest = remember(path, context) {
                                    ImageRequest.Builder(context)
                                        .data(File(path))
                                        .size(280)
                                        .crossfade(false)
                                        .build()
                                }
                                Box {
                                    AsyncImage(
                                        model = previewRequest,
                                        contentDescription = "Foto terlampir",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(92.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, semantic.border, RoundedCornerShape(12.dp)),
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(24.dp)
                                            .clickable {
                                                if (idx in imagePaths.indices) imagePaths.removeAt(idx)
                                            },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Close, "Hapus foto", tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Checklist builder
                    Text("Checklist Catatan", style = MaterialTheme.typography.labelLarge)
                    checklist.forEachIndexed { idx, entry ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = entry.checked,
                                onCheckedChange = { checklist[idx] = entry.copy(checked = it) },
                            )
                            Text(entry.text, modifier = Modifier.weight(1f))
                            IconButton(onClick = { checklist.removeAt(idx) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Hapus", tint = semantic.mutedText)
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newCheckText,
                            onValueChange = { newCheckText = it },
                            label = { Text("Tambah item checklist") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        FilledTonalButton(
                            onClick = {
                                if (newCheckText.isNotBlank()) {
                                    checklist.add(ChecklistEntry(false, newCheckText.trim()))
                                    newCheckText = ""
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.CheckBox, null)
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
