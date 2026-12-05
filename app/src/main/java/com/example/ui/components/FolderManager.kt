package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FolderModule
import com.example.data.model.WorkspaceFolder
import com.example.ui.theme.LocalDhanProColors

private val FolderColorOptions = listOf(
    "#4F46E5", // Deep Indigo
    "#10B981", // Emerald Mint
    "#F59E0B", // Warm Amber
    "#0EA5E9", // Sky
    "#EC4899", // Rose
    "#8B5CF6", // Violet
)

@Composable
fun FolderManagerBar(
    module: FolderModule,
    folders: List<WorkspaceFolder>,
    selectedFolderId: String?,
    totalItemCount: Int,
    itemCountByFolder: Map<String?, Int>,
    onSelectFolder: (String?) -> Unit,
    onCreateFolder: (name: String, colorHex: String) -> Unit,
    onRenameFolder: (folderId: String, newName: String) -> Unit,
    onDeleteFolder: (folderId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<WorkspaceFolder?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = module.titleId,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            FilledTonalButton(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("new_folder_${module.name.lowercase()}"),
            ) {
                Icon(
                    Icons.Rounded.CreateNewFolder,
                    contentDescription = "Folder Baru",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("+ Folder Baru", style = MaterialTheme.typography.labelLarge)
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "all_items") {
                val selected = selectedFolderId == null
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else semantic.border,
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectFolder(null) }
                        .testTag("folder_chip_all"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else semantic.mutedText,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = "Semua",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "$totalItemCount item",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                            )
                        }
                    }
                }
            }

            items(folders, key = { it.id }) { folder ->
                val selected = selectedFolderId == folder.id
                val accent = parseHexColor(folder.colorHex, MaterialTheme.colorScheme.primary)
                val count = itemCountByFolder[folder.id] ?: 0
                var menuExpanded by remember { mutableStateOf(false) }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) accent.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accent else semantic.border,
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectFolder(folder.id) }
                        .testTag("folder_chip_${folder.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.width(105.dp)) {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$count item",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = "Opsi Folder",
                                    tint = semantic.mutedText,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Ubah Nama") },
                                    leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                                    onClick = {
                                        menuExpanded = false
                                        renameTarget = folder
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Hapus Folder", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        if (selected) onSelectFolder(null)
                                        onDeleteFolder(folder.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        FolderEditorDialog(
            title = "Buat ${module.titleId}",
            initialName = "",
            initialColorHex = FolderColorOptions.first(),
            showColorPicker = true,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, colorHex ->
                showCreateDialog = false
                onCreateFolder(name, colorHex)
            },
        )
    }

    renameTarget?.let { target ->
        FolderEditorDialog(
            title = "Ubah Nama Folder",
            initialName = target.name,
            initialColorHex = target.colorHex,
            showColorPicker = false,
            onDismiss = { renameTarget = null },
            onConfirm = { newName, _ ->
                renameTarget = null
                onRenameFolder(target.id, newName)
            },
        )
    }
}

@Composable
private fun FolderEditorDialog(
    title: String,
    initialName: String,
    initialColorHex: String,
    showColorPicker: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorHex: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedHex by remember { mutableStateOf(initialColorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Folder") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showColorPicker) {
                    Text("Warna Label", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FolderColorOptions.forEach { hex ->
                            val c = parseHexColor(hex, Color.Blue)
                            val active = hex == selectedHex
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .then(
                                        if (active) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { selectedHex = hex }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim(), selectedHex) },
                enabled = name.isNotBlank(),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

@Composable
fun MoveToFolderDialog(
    title: String,
    folders: List<WorkspaceFolder>,
    currentFolderId: String?,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    var pickedId by remember { mutableStateOf(currentFolderId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { pickedId = null }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = pickedId == null, onClick = { pickedId = null })
                    Spacer(Modifier.width(8.dp))
                    Text("Tanpa Folder", fontWeight = FontWeight.Medium)
                }
                folders.forEach { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { pickedId = folder.id }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = pickedId == folder.id, onClick = { pickedId = folder.id })
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = parseHexColor(folder.colorHex, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(folder.name)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(pickedId) }) { Text("Pindahkan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}
