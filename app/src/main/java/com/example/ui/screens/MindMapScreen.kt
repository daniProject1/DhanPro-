package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.UiState
import com.example.data.model.FolderModule
import com.example.data.model.MindMapDoc
import com.example.data.model.MindMapNode
import com.example.data.model.WorkspaceFolder
import com.example.ui.components.BentoCard
import com.example.ui.components.DhanProEmptyState
import com.example.ui.components.DhanProErrorBanner
import com.example.ui.components.DhanProFooter
import com.example.ui.components.DhanProLoadingBox
import com.example.ui.components.FolderManagerBar
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.dhanProGlassBorderBrush
import com.example.ui.components.dhanProGlassContainerColor
import com.example.ui.components.dhanProGlassSheen
import com.example.ui.components.dhanProGrainOverlay
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalDhanProColors
import kotlin.math.cos
import kotlin.math.sin

private val MindMapNodeColors = listOf(
    "#4F46E5", // Indigo
    "#10B981", // Emerald
    "#F59E0B", // Amber
    "#0EA5E9", // Sky
    "#EC4899", // Rose
    "#8B5CF6", // Violet
)

@Composable
fun MindMapScreen(
    foldersState: UiState<List<WorkspaceFolder>>,
    mindMapsState: UiState<List<MindMapDoc>>,
    activeMindMapId: String?,
    activeNodesState: UiState<List<MindMapNode>>,
    onSelectMindMap: (String?) -> Unit,
    onCreateFolder: (String, String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onCreateMindMap: (title: String, folderId: String?, rootTopic: String) -> Unit,
    onMoveMindMap: (String, String?) -> Unit,
    onDeleteMindMap: (String) -> Unit,
    onAddBranch: (mindMapId: String, label: String, parentId: String?, colorHex: String, posX: Double, posY: Double) -> Unit,
    onUpdateNode: (mindMapId: String, nodeId: String, label: String, colorHex: String) -> Unit,
    onUpdateNodePosition: (mindMapId: String, nodeId: String, posX: Double, posY: Double) -> Unit,
    onDeleteNode: (mindMapId: String, nodeId: String) -> Unit,
    onConvertToTodos: (List<MindMapNode>) -> Unit,
) {
    val folders = (foldersState as? UiState.Success)?.data.orEmpty()
    val mindMaps = (mindMapsState as? UiState.Success)?.data.orEmpty()
    val activeMindMap = mindMaps.firstOrNull { it.id == activeMindMapId }

    if (activeMindMap != null) {
        BackHandler { onSelectMindMap(null) }
        val nodes = (activeNodesState as? UiState.Success)?.data.orEmpty()
        MindMapCanvasView(
            mindMap = activeMindMap,
            nodes = nodes,
            isLoading = activeNodesState is UiState.Loading,
            error = (activeNodesState as? UiState.Error)?.message,
            onBack = { onSelectMindMap(null) },
            onAddBranch = { label, parentId, colorHex, x, y ->
                onAddBranch(activeMindMap.id, label, parentId, colorHex, x, y)
            },
            onUpdateNode = { nodeId, label, colorHex ->
                onUpdateNode(activeMindMap.id, nodeId, label, colorHex)
            },
            onUpdateNodePosition = { nodeId, x, y ->
                onUpdateNodePosition(activeMindMap.id, nodeId, x, y)
            },
            onDeleteNode = { nodeId -> onDeleteNode(activeMindMap.id, nodeId) },
            onConvertToTodos = { onConvertToTodos(nodes) },
        )
    } else {
        MindMapFolderBrowser(
            folders = folders,
            mindMaps = mindMaps,
            isLoading = mindMapsState is UiState.Loading,
            error = (mindMapsState as? UiState.Error)?.message ?: (foldersState as? UiState.Error)?.message,
            onOpenMindMap = { onSelectMindMap(it.id) },
            onCreateFolder = onCreateFolder,
            onRenameFolder = onRenameFolder,
            onDeleteFolder = onDeleteFolder,
            onCreateMindMap = onCreateMindMap,
            onMoveMindMap = onMoveMindMap,
            onDeleteMindMap = onDeleteMindMap,
        )
    }
}

@Composable
private fun MindMapFolderBrowser(
    folders: List<WorkspaceFolder>,
    mindMaps: List<MindMapDoc>,
    isLoading: Boolean,
    error: String?,
    onOpenMindMap: (MindMapDoc) -> Unit,
    onCreateFolder: (String, String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onCreateMindMap: (String, String?, String) -> Unit,
    onMoveMindMap: (String, String?) -> Unit,
    onDeleteMindMap: (String) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf<MindMapDoc?>(null) }

    val filtered = remember(mindMaps, selectedFolderId) {
        if (selectedFolderId == null) mindMaps else mindMaps.filter { it.folderId == selectedFolderId }
    }
    val counts = remember(mindMaps) { mindMaps.groupingBy { it.folderId }.eachCount() }
    val folderById = remember(folders) { folders.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "mm_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    SectionEyebrow(text = "Peta Pikiran & Ide")
                    Text("Mind Mapping", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Kanvas peta pikiran terpisah per proyek atau ide.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("create_mindmap_button"),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Mind Map Baru")
                }
            }
        }

        item(key = "mm_folders", contentType = "folders") {
            FolderManagerBar(
                module = FolderModule.MIND_MAP,
                folders = folders,
                selectedFolderId = selectedFolderId,
                totalItemCount = mindMaps.size,
                itemCountByFolder = counts,
                onSelectFolder = { selectedFolderId = it },
                onCreateFolder = onCreateFolder,
                onRenameFolder = onRenameFolder,
                onDeleteFolder = onDeleteFolder,
            )
        }

        if (error != null) {
            item(key = "mm_error", contentType = "error") { DhanProErrorBanner(error) }
        }

        if (isLoading && mindMaps.isEmpty()) {
            item(key = "mm_loading", contentType = "loading") { DhanProLoadingBox() }
        } else if (filtered.isEmpty()) {
            item(key = "mm_empty", contentType = "empty") {
                DhanProEmptyState(
                    icon = Icons.Rounded.Hub,
                    title = if (selectedFolderId == null) "Belum ada Mind Map" else "Folder ini masih kosong",
                    subtitle = "Buat kanvas peta pikiran baru untuk memetakan ide bercabang dari topik utama.",
                    actionLabel = "+ Buat Mind Map Baru",
                    onAction = { showCreateDialog = true },
                )
            }
        } else {
            items(
                items = filtered,
                key = { it.id },
                contentType = { "mindmap_card" },
            ) { mm ->
                val folder = folderById[mm.folderId]
                var menuExpanded by remember { mutableStateOf(false) }

                BentoCard(
                    onClick = { onOpenMindMap(mm) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Hub, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Column {
                                Text(mm.title, style = MaterialTheme.typography.titleMedium)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.Folder, null, tint = semantic.mutedText, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = folder?.name ?: "Tanpa Folder",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.mutedText,
                                    )
                                }
                            }
                        }

                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi Mind Map")
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("Pindahkan ke Folder") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null) },
                                    onClick = {
                                        menuExpanded = false
                                        moveTarget = mm
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Hapus Mind Map", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteMindMap(mm.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "mm_footer", contentType = "footer") {
            DhanProFooter()
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var rootTopic by remember { mutableStateOf("") }
        var pickedFolder by remember { mutableStateOf(selectedFolderId) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Buat Mind Map Baru", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul Mind Map") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = rootTopic,
                        onValueChange = { rootTopic = it },
                        label = { Text("Topik Utama (Node Pusat)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (folders.isNotEmpty()) {
                        Text("Pilih Folder", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = pickedFolder == null,
                                onClick = { pickedFolder = null },
                                label = { Text("Tanpa Folder") },
                            )
                            folders.take(3).forEach { f ->
                                FilterChip(
                                    selected = pickedFolder == f.id,
                                    onClick = { pickedFolder = f.id },
                                    label = { Text(f.name) },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateDialog = false
                        onCreateMindMap(title, pickedFolder, rootTopic)
                    },
                    enabled = title.isNotBlank(),
                ) { Text("Buat") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Batal") } },
        )
    }

    moveTarget?.let { mm ->
        MoveToFolderDialog(
            title = "Pindahkan '${mm.title}'",
            folders = folders,
            currentFolderId = mm.folderId,
            onDismiss = { moveTarget = null },
            onConfirm = { newFolderId ->
                moveTarget = null
                onMoveMindMap(mm.id, newFolderId)
            },
        )
    }
}

@Composable
private fun MindMapCanvasView(
    mindMap: MindMapDoc,
    nodes: List<MindMapNode>,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onAddBranch: (label: String, parentId: String?, colorHex: String, posX: Double, posY: Double) -> Unit,
    onUpdateNode: (nodeId: String, label: String, colorHex: String) -> Unit,
    onUpdateNodePosition: (nodeId: String, posX: Double, posY: Double) -> Unit,
    onDeleteNode: (nodeId: String) -> Unit,
    onConvertToTodos: () -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val density = LocalDensity.current

    var panX by remember(mindMap.id) { mutableFloatStateOf(0f) }
    var panY by remember(mindMap.id) { mutableFloatStateOf(0f) }
    var zoom by remember(mindMap.id) { mutableFloatStateOf(1f) }
    val localPositions = remember(mindMap.id) { mutableMapOf<String, Pair<Double, Double>>() }

    var selectedNodeId by remember(mindMap.id) { mutableStateOf<String?>(null) }
    var showAddBranchFor by remember { mutableStateOf<MindMapNode?>(null) }
    var showEditNode by remember { mutableStateOf<MindMapNode?>(null) }

    val selectedNode = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.firstOrNull { it.rootNode } ?: nodes.firstOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.82f else 0.88f),
            border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dhanProGlassSheen(isDark = semantic.isDark)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onBack,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kembali ke Daftar Folder")
                    }
                    OutlinedButton(
                        onClick = onConvertToTodos,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Rounded.TaskAlt, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Jadikan Tugas", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = mindMap.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { zoom = (zoom - 0.15f).coerceAtLeast(0.55f) }) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Perkecil")
                        }
                        IconButton(onClick = { zoom = (zoom + 0.15f).coerceAtMost(1.6f) }) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Perbesar")
                        }
                        FilledTonalButton(
                            onClick = {
                                if (selectedNode != null) showAddBranchFor = selectedNode
                            },
                            enabled = selectedNode != null,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cabang")
                        }
                    }
                }
            }
        }

        if (error != null) {
            Box(modifier = Modifier.padding(12.dp)) { DhanProErrorBanner(error) }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .dhanProGrainOverlay(isDark = semantic.isDark, alpha = 0.45f)
                .pointerInput(mindMap.id) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        panX += dragAmount.x
                        panY += dragAmount.y
                    }
                },
        ) {
            if (isLoading && nodes.isEmpty()) {
                DhanProLoadingBox(modifier = Modifier.align(Alignment.Center))
            } else {
                val dotColor = semantic.border
                val nodeById = remember(nodes) { nodes.associateBy { it.id } }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 28.dp.toPx() * zoom
                    var gx = panX % step
                    while (gx < size.width) {
                        var gy = panY % step
                        while (gy < size.height) {
                            drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(gx, gy))
                            gy += step
                        }
                        gx += step
                    }

                    val cx0 = size.width / 2f + panX
                    val cy0 = size.height / 2f + panY

                    nodes.forEach { node ->
                        val pid = node.parentId ?: return@forEach
                        val parent = nodeById[pid] ?: return@forEach
                        val pPos = localPositions[parent.id] ?: (parent.posX to parent.posY)
                        val cPos = localPositions[node.id] ?: (node.posX to node.posY)

                        val px = cx0 + with(density) { pPos.first.toFloat().dp.toPx() } * zoom
                        val py = cy0 + with(density) { pPos.second.toFloat().dp.toPx() } * zoom
                        val cx = cx0 + with(density) { cPos.first.toFloat().dp.toPx() } * zoom
                        val cy = cy0 + with(density) { cPos.second.toFloat().dp.toPx() } * zoom

                        val branchColor = parseHexColor(node.colorHex, Color(0xFF4F46E5))
                        val midX = (px + cx) / 2f
                        val path = Path().apply {
                            moveTo(px, py)
                            cubicTo(midX, py, midX, cy, cx, cy)
                        }
                        drawPath(
                            path = path,
                            color = branchColor.copy(alpha = 0.78f),
                            style = Stroke(width = 2.8.dp.toPx() * zoom, cap = StrokeCap.Round),
                        )
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val widthPx = with(density) { maxWidth.toPx() }
                    val heightPx = with(density) { maxHeight.toPx() }

                    nodes.forEach { node ->
                        val pos = localPositions[node.id] ?: (node.posX to node.posY)
                        val accent = parseHexColor(node.colorHex, MaterialTheme.colorScheme.primary)
                        val isSelected = selectedNode?.id == node.id
                        val nodeW = if (node.rootNode) (156 * zoom).dp else (136 * zoom).dp
                        val nodeH = (52 * zoom).dp

                        val baseX = widthPx / 2f + with(density) { pos.first.toFloat().dp.toPx() } * zoom -
                            with(density) { (nodeW / 2).toPx() }
                        val baseY = heightPx / 2f + with(density) { pos.second.toFloat().dp.toPx() } * zoom -
                            with(density) { (nodeH / 2).toPx() }

                        var dragDx by remember(node.id, node.posX) { mutableStateOf(0.0) }
                        var dragDy by remember(node.id, node.posY) { mutableStateOf(0.0) }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (node.rootNode) accent else dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.86f else 0.90f),
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.5.dp,
                                color = if (node.rootNode) Color.White.copy(alpha = 0.9f) else accent,
                            ),
                            shadowElevation = if (isSelected) 4.dp else 1.dp,
                            modifier = Modifier
                                .graphicsLayer {
                                    translationX = baseX + panX + (dragDx.toFloat() * density.density * zoom)
                                    translationY = baseY + panY + (dragDy.toFloat() * density.density * zoom)
                                }
                                .width(nodeW)
                                .clip(RoundedCornerShape(50))
                                .pointerInput(node.id) {
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragDx += dragAmount.x / (density.density * zoom)
                                            dragDy += dragAmount.y / (density.density * zoom)
                                            localPositions[node.id] = (pos.first + dragDx) to (pos.second + dragDy)
                                        },
                                        onDragEnd = {
                                            val nx = node.posX + dragDx
                                            val ny = node.posY + dragDy
                                            dragDx = 0.0
                                            dragDy = 0.0
                                            onUpdateNodePosition(node.id, nx, ny)
                                        },
                                    )
                                }
                                .clickable { selectedNodeId = node.id },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = node.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (node.rootNode) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (node.rootNode) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Selected Node Action Bar (Frosted Glass)
        if (selectedNode != null) {
            Surface(
                color = dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.84f else 0.90f),
                border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .dhanProGlassSheen(isDark = semantic.isDark)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Node Terpilih", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        Text(selectedNode.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = { showEditNode = selectedNode }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Node")
                        }
                        if (!selectedNode.rootNode) {
                            IconButton(onClick = {
                                onDeleteNode(selectedNode.id)
                                selectedNodeId = null
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus Node", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Button(
                            onClick = { showAddBranchFor = selectedNode },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cabang")
                        }
                    }
                }
            }
        }
    }

    showAddBranchFor?.let { parent ->
        MindMapNodeDialog(
            title = "Tambah Cabang dari '${parent.label}'",
            initialLabel = "",
            initialColorHex = MindMapNodeColors[nodes.size % MindMapNodeColors.size],
            onDismiss = { showAddBranchFor = null },
            onConfirm = { label, colorHex ->
                showAddBranchFor = null
                val siblingCount = nodes.count { it.parentId == parent.id }
                val angle = (siblingCount * 55.0 - 90.0) * (Math.PI / 180.0)
                val radius = 155.0
                val nx = parent.posX + cos(angle) * radius
                val ny = parent.posY + sin(angle) * radius
                onAddBranch(label, parent.id, colorHex, nx, ny)
            },
        )
    }

    showEditNode?.let { target ->
        MindMapNodeDialog(
            title = "Edit Node",
            initialLabel = target.label,
            initialColorHex = target.colorHex,
            onDismiss = { showEditNode = null },
            onConfirm = { label, colorHex ->
                showEditNode = null
                onUpdateNode(target.id, label, colorHex)
            },
        )
    }
}

@Composable
private fun MindMapNodeDialog(
    title: String,
    initialLabel: String,
    initialColorHex: String,
    onDismiss: () -> Unit,
    onConfirm: (label: String, colorHex: String) -> Unit,
) {
    var label by remember { mutableStateOf(initialLabel) }
    var selectedHex by remember { mutableStateOf(initialColorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Teks Node") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Warna Cabang", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MindMapNodeColors.forEach { hex ->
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
        },
        confirmButton = {
            Button(
                onClick = { if (label.isNotBlank()) onConfirm(label.trim(), selectedHex) },
                enabled = label.isNotBlank(),
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
