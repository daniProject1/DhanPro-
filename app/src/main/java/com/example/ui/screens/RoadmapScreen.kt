package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.model.ChecklistEntry
import com.example.data.model.FolderModule
import com.example.data.model.Roadmap
import com.example.data.model.RoadmapNode
import com.example.data.model.RoadmapNodeStatus
import com.example.data.model.WorkspaceFolder
import com.example.ui.components.BentoCard
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DhanProEmptyState
import com.example.ui.components.DhanProErrorBanner
import com.example.ui.components.DhanProFooter
import com.example.ui.components.DhanProLoadingBox
import com.example.ui.components.FolderManagerBar
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.dhanProGlassBorderBrush
import com.example.ui.components.dhanProGlassContainerColor
import com.example.ui.components.dhanProGlassSheen
import com.example.ui.components.dhanProGrainOverlay
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalDhanProColors

@Composable
fun RoadmapScreen(
    foldersState: UiState<List<WorkspaceFolder>>,
    roadmapsState: UiState<List<Roadmap>>,
    activeRoadmapId: String?,
    activeNodesState: UiState<List<RoadmapNode>>,
    onSelectRoadmap: (String?) -> Unit,
    onCreateFolder: (name: String, colorHex: String) -> Unit,
    onRenameFolder: (folderId: String, newName: String) -> Unit,
    onDeleteFolder: (folderId: String) -> Unit,
    onCreateRoadmap: (title: String, description: String, folderId: String?, targetDate: String?) -> Unit,
    onMoveRoadmap: (roadmapId: String, folderId: String?) -> Unit,
    onDeleteRoadmap: (roadmapId: String) -> Unit,
    onAddNode: (roadmapId: String, title: String, parentId: String?, posX: Double, posY: Double, summary: String, targetDate: String?) -> Unit,
    onUpdateNode: (roadmapId: String, nodeId: String, title: String, status: RoadmapNodeStatus, summary: String, notes: String, links: List<String>, checklist: List<String>, targetDate: String?) -> Unit,
    onUpdateNodePosition: (roadmapId: String, nodeId: String, posX: Double, posY: Double) -> Unit,
    onDeleteNode: (roadmapId: String, nodeId: String) -> Unit,
    onAutoLayout: (roadmapId: String, nodes: List<RoadmapNode>) -> Unit,
) {
    val folders = (foldersState as? UiState.Success)?.data.orEmpty()
    val roadmaps = (roadmapsState as? UiState.Success)?.data.orEmpty()
    val activeRoadmap = roadmaps.firstOrNull { it.id == activeRoadmapId }

    if (activeRoadmap != null) {
        BackHandler { onSelectRoadmap(null) }
        val folderName = folders.firstOrNull { it.id == activeRoadmap.folderId }?.name ?: "Tanpa Folder"
        val nodes = (activeNodesState as? UiState.Success)?.data.orEmpty()
        RoadmapCanvasView(
            roadmap = activeRoadmap,
            folderName = folderName,
            nodes = nodes,
            isLoading = activeNodesState is UiState.Loading,
            error = (activeNodesState as? UiState.Error)?.message,
            onBack = { onSelectRoadmap(null) },
            onAddNode = { title, parentId, x, y, summary, targetDate ->
                onAddNode(activeRoadmap.id, title, parentId, x, y, summary, targetDate)
            },
            onUpdateNode = { nodeId, title, status, summary, notes, links, checklist, targetDate ->
                onUpdateNode(activeRoadmap.id, nodeId, title, status, summary, notes, links, checklist, targetDate)
            },
            onUpdateNodePosition = { nodeId, x, y ->
                onUpdateNodePosition(activeRoadmap.id, nodeId, x, y)
            },
            onDeleteNode = { nodeId -> onDeleteNode(activeRoadmap.id, nodeId) },
            onAutoLayout = { onAutoLayout(activeRoadmap.id, nodes) },
        )
    } else {
        RoadmapFolderBrowser(
            folders = folders,
            roadmaps = roadmaps,
            isLoading = roadmapsState is UiState.Loading,
            error = (roadmapsState as? UiState.Error)?.message ?: (foldersState as? UiState.Error)?.message,
            onOpenRoadmap = { onSelectRoadmap(it.id) },
            onCreateFolder = onCreateFolder,
            onRenameFolder = onRenameFolder,
            onDeleteFolder = onDeleteFolder,
            onCreateRoadmap = onCreateRoadmap,
            onMoveRoadmap = onMoveRoadmap,
            onDeleteRoadmap = onDeleteRoadmap,
        )
    }
}

@Composable
private fun RoadmapFolderBrowser(
    folders: List<WorkspaceFolder>,
    roadmaps: List<Roadmap>,
    isLoading: Boolean,
    error: String?,
    onOpenRoadmap: (Roadmap) -> Unit,
    onCreateFolder: (String, String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onCreateRoadmap: (String, String, String?, String?) -> Unit,
    onMoveRoadmap: (String, String?) -> Unit,
    onDeleteRoadmap: (String) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var showCreateRoadmapDialog by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf<Roadmap?>(null) }

    val filteredRoadmaps = remember(roadmaps, selectedFolderId) {
        if (selectedFolderId == null) roadmaps else roadmaps.filter { it.folderId == selectedFolderId }
    }
    val countsByFolder = remember(roadmaps) { roadmaps.groupingBy { it.folderId }.eachCount() }
    val folderById = remember(folders) { folders.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "roadmap_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    SectionEyebrow(text = "Peta Belajar Interaktif")
                    Text("Learning Roadmap", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Setiap roadmap tersimpan terpisah dalam folder belajar Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { showCreateRoadmapDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("create_roadmap_button"),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Roadmap Baru")
                }
            }
        }

        item(key = "roadmap_folders", contentType = "folders") {
            FolderManagerBar(
                module = FolderModule.ROADMAP,
                folders = folders,
                selectedFolderId = selectedFolderId,
                totalItemCount = roadmaps.size,
                itemCountByFolder = countsByFolder,
                onSelectFolder = { selectedFolderId = it },
                onCreateFolder = onCreateFolder,
                onRenameFolder = onRenameFolder,
                onDeleteFolder = onDeleteFolder,
            )
        }

        if (error != null) {
            item(key = "roadmap_error", contentType = "error") { DhanProErrorBanner(error) }
        }

        if (isLoading && roadmaps.isEmpty()) {
            item(key = "roadmap_loading", contentType = "loading") { DhanProLoadingBox() }
        } else if (filteredRoadmaps.isEmpty()) {
            item(key = "roadmap_empty", contentType = "empty") {
                DhanProEmptyState(
                    icon = Icons.Rounded.Route,
                    title = if (selectedFolderId == null) "Belum ada Learning Roadmap" else "Folder ini masih kosong",
                    subtitle = "Buat kanvas roadmap baru yang bersih untuk merancang jalur belajar langkah demi langkah.",
                    actionLabel = "+ Buat Roadmap Baru",
                    actionTestTag = "empty_create_roadmap",
                    onAction = { showCreateRoadmapDialog = true },
                )
            }
        } else {
            items(
                items = filteredRoadmaps,
                key = { it.id },
                contentType = { "roadmap_card" },
            ) { roadmap ->
                val folder = folderById[roadmap.folderId]
                var menuExpanded by remember { mutableStateOf(false) }

                BentoCard(
                    onClick = { onOpenRoadmap(roadmap) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("roadmap_card_${roadmap.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    color = if (folder != null) {
                                        parseHexColor(folder.colorHex, MaterialTheme.colorScheme.primary).copy(alpha = 0.12f)
                                    } else semantic.subtleSurface,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Folder,
                                            null,
                                            tint = if (folder != null) parseHexColor(folder.colorHex, MaterialTheme.colorScheme.primary) else semantic.mutedText,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = folder?.name ?: "Tanpa Folder",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.mutedText,
                                        )
                                    }
                                }
                                if (!roadmap.targetDate.isNullOrBlank()) {
                                    StatusPillBadge(
                                        text = "Target ${roadmap.targetDate}",
                                        textColor = semantic.warning,
                                        backgroundColor = semantic.warningContainer,
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi Roadmap")
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Pindahkan ke Folder") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null) },
                                        onClick = {
                                            menuExpanded = false
                                            moveTarget = roadmap
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Hapus Roadmap", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onDeleteRoadmap(roadmap.id)
                                        },
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(roadmap.title, style = MaterialTheme.typography.titleLarge)
                                if (roadmap.description.isNotBlank()) {
                                    Text(
                                        text = roadmap.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.mutedText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "${roadmap.completedNodeCount}/${roadmap.nodeCount} topik selesai",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.mutedText,
                                )
                            }
                            CircularProgressRing(
                                progress = roadmap.progressPercent / 100f,
                                ringColor = if (roadmap.progressPercent == 100) semantic.success else MaterialTheme.colorScheme.primary,
                                trackColor = semantic.subtleSurface,
                                centerLabel = "${roadmap.progressPercent}%",
                                size = 56.dp,
                                strokeWidth = 5.dp,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { roadmap.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape),
                            color = if (roadmap.progressPercent == 100) semantic.success else MaterialTheme.colorScheme.primary,
                            trackColor = semantic.subtleSurface,
                        )
                    }
                }
            }
        }

        item(key = "roadmap_footer", contentType = "footer") {
            DhanProFooter()
        }
    }

    if (showCreateRoadmapDialog) {
        CreateRoadmapDialog(
            folders = folders,
            initialFolderId = selectedFolderId,
            onDismiss = { showCreateRoadmapDialog = false },
            onConfirm = { title, desc, folderId, targetDate ->
                showCreateRoadmapDialog = false
                onCreateRoadmap(title, desc, folderId, targetDate)
            },
        )
    }

    moveTarget?.let { rm ->
        MoveToFolderDialog(
            title = "Pindahkan '${rm.title}'",
            folders = folders,
            currentFolderId = rm.folderId,
            onDismiss = { moveTarget = null },
            onConfirm = { newFolderId ->
                moveTarget = null
                onMoveRoadmap(rm.id, newFolderId)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoadmapCanvasView(
    roadmap: Roadmap,
    folderName: String,
    nodes: List<RoadmapNode>,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onAddNode: (title: String, parentId: String?, posX: Double, posY: Double, summary: String, targetDate: String?) -> Unit,
    onUpdateNode: (nodeId: String, title: String, status: RoadmapNodeStatus, summary: String, notes: String, links: List<String>, checklist: List<String>, targetDate: String?) -> Unit,
    onUpdateNodePosition: (nodeId: String, posX: Double, posY: Double) -> Unit,
    onDeleteNode: (nodeId: String) -> Unit,
    onAutoLayout: () -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val density = LocalDensity.current

    var panX by remember(roadmap.id) { mutableFloatStateOf(0f) }
    var panY by remember(roadmap.id) { mutableFloatStateOf(80f) }
    var zoom by remember(roadmap.id) { mutableFloatStateOf(1f) }
    val localPositions = remember(roadmap.id) { mutableMapOf<String, Pair<Double, Double>>() }

    var showAddNodeDialog by remember { mutableStateOf<String?>(null) } // parentId or "" for root
    var detailNode by remember { mutableStateOf<RoadmapNode?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header Bar (Frosted Glass)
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = onBack,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("back_to_roadmap_folders"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kembali ke Daftar Folder")
                    }
                    StatusPillBadge(
                        text = "${roadmap.progressPercent}% Selesai",
                        textColor = semantic.success,
                        backgroundColor = semantic.successContainer,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = roadmap.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = { zoom = (zoom - 0.15f).coerceAtLeast(0.55f) }) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Perkecil")
                        }
                        IconButton(onClick = { zoom = (zoom + 0.15f).coerceAtMost(1.6f) }) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Perbesar")
                        }
                        IconButton(onClick = onAutoLayout) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Atur Otomatis")
                        }
                        FilledTonalButton(
                            onClick = { showAddNodeDialog = "" },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("add_roadmap_node_button"),
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Topik")
                        }
                    }
                }
            }
        }

        if (error != null) {
            Box(modifier = Modifier.padding(12.dp)) { DhanProErrorBanner(error) }
        }

        // Interactive Canvas with Grain Texture
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .dhanProGrainOverlay(isDark = semantic.isDark, alpha = 0.45f)
                .pointerInput(roadmap.id) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        panX += dragAmount.x
                        panY += dragAmount.y
                    }
                },
        ) {
            if (isLoading && nodes.isEmpty()) {
                DhanProLoadingBox(modifier = Modifier.align(Alignment.Center))
            } else if (nodes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DhanProEmptyState(
                        icon = Icons.Rounded.Route,
                        title = "Kanvas Roadmap Masih Kosong",
                        subtitle = "Tambahkan topik pertama untuk mulai menyusun peta belajar interaktif Anda.",
                        actionLabel = "+ Tambah Topik Pertama",
                        onAction = { showAddNodeDialog = "" },
                    )
                }
            } else {
                val primaryColor = MaterialTheme.colorScheme.primary
                val completedPathColor = semantic.success
                val dotColor = semantic.border
                val nodeById = remember(nodes) { nodes.associateBy { it.id } }

                // Grid & Curved Bezier Milestone Path Connectors
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 28.dp.toPx() * zoom
                    val startX = (panX % step)
                    val startY = (panY % step)
                    var gx = startX
                    while (gx < size.width) {
                        var gy = startY
                        while (gy < size.height) {
                            drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(gx, gy))
                            gy += step
                        }
                        gx += step
                    }

                    val centerOffsetX = size.width / 2f + panX
                    val topOffsetY = panY
                    val cardH = with(density) { 94.dp.toPx() } * zoom

                    nodes.forEach { node ->
                        val pid = node.parentId ?: return@forEach
                        val parent = nodeById[pid] ?: return@forEach
                        val pPos = localPositions[parent.id] ?: (parent.posX to parent.posY)
                        val cPos = localPositions[node.id] ?: (node.posX to node.posY)

                        val px = centerOffsetX + with(density) { pPos.first.toFloat().dp.toPx() } * zoom
                        val py = topOffsetY + with(density) { pPos.second.toFloat().dp.toPx() } * zoom + cardH
                        val cx = centerOffsetX + with(density) { cPos.first.toFloat().dp.toPx() } * zoom
                        val cy = topOffsetY + with(density) { cPos.second.toFloat().dp.toPx() } * zoom

                        val midY = (py + cy) / 2f
                        val path = Path().apply {
                            moveTo(px, py)
                            cubicTo(px, midY, cx, midY, cx, cy)
                        }
                        val isCompletedEdge = parent.statusEnum == RoadmapNodeStatus.COMPLETED &&
                            node.statusEnum == RoadmapNodeStatus.COMPLETED
                        val edgeColor = if (isCompletedEdge) completedPathColor else primaryColor

                        drawPath(
                            path = path,
                            color = edgeColor.copy(alpha = 0.16f),
                            style = Stroke(width = 7.dp.toPx() * zoom, cap = StrokeCap.Round),
                        )
                        drawPath(
                            path = path,
                            color = edgeColor.copy(alpha = 0.85f),
                            style = Stroke(width = 2.8.dp.toPx() * zoom, cap = StrokeCap.Round),
                        )
                        drawCircle(color = edgeColor, radius = 4.5.dp.toPx() * zoom, center = Offset(cx, cy))
                    }
                }

                // Draggable Milestone Node Cards using GPU graphicsLayer translation (zero relayout on pan/drag)
                androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val widthPx = with(density) { maxWidth.toPx() }
                    val cardWidthDp = (196 * zoom).dp
                    val halfCardWidthPx = with(density) { (cardWidthDp / 2).toPx() }

                    nodes.forEach { node ->
                        val pos = localPositions[node.id] ?: (node.posX to node.posY)
                        val baseX = widthPx / 2f + with(density) { pos.first.toFloat().dp.toPx() } * zoom - halfCardWidthPx
                        val baseY = with(density) { pos.second.toFloat().dp.toPx() } * zoom

                        val status = node.statusEnum
                        val (badgeTextColor, badgeBg) = when (status) {
                            RoadmapNodeStatus.NOT_STARTED -> semantic.mutedText to semantic.subtleSurface
                            RoadmapNodeStatus.IN_PROGRESS -> semantic.warning to semantic.warningContainer
                            RoadmapNodeStatus.COMPLETED -> semantic.success to semantic.successContainer
                        }

                        var dragOffsetX by remember(node.id, node.posX) { mutableStateOf(0.0) }
                        var dragOffsetY by remember(node.id, node.posY) { mutableStateOf(0.0) }

                        Surface(
                            shape = RoundedCornerShape((18 * zoom).dp),
                            color = dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.86f else 0.90f),
                            border = BorderStroke(
                                width = if (status == RoadmapNodeStatus.NOT_STARTED) 1.dp else 1.75.dp,
                                color = when (status) {
                                    RoadmapNodeStatus.COMPLETED -> semantic.success
                                    RoadmapNodeStatus.IN_PROGRESS -> semantic.warning
                                    RoadmapNodeStatus.NOT_STARTED -> semantic.border
                                },
                            ),
                            shadowElevation = if (status == RoadmapNodeStatus.IN_PROGRESS) 4.dp else 2.dp,
                            modifier = Modifier
                                .graphicsLayer {
                                    translationX = baseX + panX + (dragOffsetX.toFloat() * density.density * zoom)
                                    translationY = baseY + panY + (dragOffsetY.toFloat() * density.density * zoom)
                                }
                                .width(cardWidthDp)
                                .clip(RoundedCornerShape((18 * zoom).dp))
                                .pointerInput(node.id) {
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val dxDp = dragAmount.x / (density.density * zoom)
                                            val dyDp = dragAmount.y / (density.density * zoom)
                                            dragOffsetX += dxDp
                                            dragOffsetY += dyDp
                                            localPositions[node.id] = (pos.first + dragOffsetX) to (pos.second + dragOffsetY)
                                        },
                                        onDragEnd = {
                                            val newX = node.posX + dragOffsetX
                                            val newY = node.posY + dragOffsetY
                                            dragOffsetX = 0.0
                                            dragOffsetY = 0.0
                                            onUpdateNodePosition(node.id, newX, newY)
                                        },
                                    )
                                }
                                .clickable { detailNode = node }
                                .testTag("roadmap_node_${node.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        // Circular Milestone Medallion (Ref #1 & #7)
                                        Surface(
                                            shape = CircleShape,
                                            color = when (status) {
                                                RoadmapNodeStatus.COMPLETED -> semantic.success
                                                RoadmapNodeStatus.IN_PROGRESS -> semantic.warning
                                                RoadmapNodeStatus.NOT_STARTED -> semantic.subtleSurface
                                            },
                                            modifier = Modifier.size(24.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                when (status) {
                                                    RoadmapNodeStatus.COMPLETED -> Icon(
                                                        Icons.Rounded.Check,
                                                        contentDescription = "Selesai",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    RoadmapNodeStatus.IN_PROGRESS -> Icon(
                                                        Icons.Rounded.PlayArrow,
                                                        contentDescription = "Berjalan",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    RoadmapNodeStatus.NOT_STARTED -> Icon(
                                                        Icons.Rounded.Route,
                                                        contentDescription = "Belum Mulai",
                                                        tint = semantic.mutedText,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                            }
                                        }
                                        StatusPillBadge(
                                            text = status.label,
                                            textColor = badgeTextColor,
                                            backgroundColor = badgeBg,
                                        )
                                    }
                                    IconButton(
                                        onClick = { showAddNodeDialog = node.id },
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Tambah Cabang",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = node.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val doneChecks = node.checklist.count { ChecklistEntry.decode(it).checked }
                                if (node.checklist.isNotEmpty() || node.notes.isNotBlank()) {
                                    Text(
                                        text = buildString {
                                            if (node.checklist.isNotEmpty()) append("$doneChecks/${node.checklist.size} sub-materi")
                                            if (node.checklist.isNotEmpty() && node.notes.isNotBlank()) append(" • ")
                                            if (node.notes.isNotBlank()) append("Ada catatan")
                                        },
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
    }

    showAddNodeDialog?.let { parentIdOrEmpty ->
        val parentNode = nodes.firstOrNull { it.id == parentIdOrEmpty }
        AddRoadmapNodeDialog(
            parentTitle = parentNode?.title,
            onDismiss = { showAddNodeDialog = null },
            onConfirm = { title, summary, targetDate ->
                showAddNodeDialog = null
                val siblingCount = nodes.count { it.parentId == parentNode?.id }
                val baseX = if (parentNode != null) {
                    parentNode.posX + ((siblingCount % 3) - 1) * 180.0
                } else {
                    (nodes.size % 2) * 140.0 - 70.0
                }
                val baseY = if (parentNode != null) {
                    parentNode.posY + 175.0
                } else {
                    nodes.size * 140.0
                }
                onAddNode(title, parentNode?.id, baseX, baseY, summary, targetDate)
            },
        )
    }

    detailNode?.let { node ->
        // Always read latest version from `nodes` if updated
        val current = nodes.firstOrNull { it.id == node.id } ?: node
        ModalBottomSheet(
            onDismissRequest = { detailNode = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            RoadmapNodeDetailSheet(
                node = current,
                onSave = { title, status, summary, notes, links, checklist, targetDate ->
                    onUpdateNode(current.id, title, status, summary, notes, links, checklist, targetDate)
                    detailNode = null
                },
                onAddChild = {
                    detailNode = null
                    showAddNodeDialog = current.id
                },
                onDelete = {
                    onDeleteNode(current.id)
                    detailNode = null
                },
            )
        }
    }
}

@Composable
private fun RoadmapNodeDetailSheet(
    node: RoadmapNode,
    onSave: (title: String, status: RoadmapNodeStatus, summary: String, notes: String, links: List<String>, checklist: List<String>, targetDate: String?) -> Unit,
    onAddChild: () -> Unit,
    onDelete: () -> Unit,
) {
    val semantic = LocalDhanProColors.current
    var title by remember(node.id) { mutableStateOf(node.title) }
    var status by remember(node.id) { mutableStateOf(node.statusEnum) }
    var summary by remember(node.id) { mutableStateOf(node.summary) }
    var notes by remember(node.id) { mutableStateOf(node.notes) }
    var targetDate by remember(node.id) { mutableStateOf(node.targetDate.orEmpty()) }
    val links = remember(node.id) { mutableStateListOf<String>().apply { addAll(node.referenceLinks) } }
    var newLink by remember { mutableStateOf("") }
    val checklist = remember(node.id) {
        mutableStateListOf<ChecklistEntry>().apply { addAll(node.checklist.map { ChecklistEntry.decode(it) }) }
    }
    var newCheckText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Detail Topik Belajar", style = MaterialTheme.typography.headlineSmall)
            OutlinedButton(onClick = onAddChild, shape = RoundedCornerShape(10.dp)) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Sub-Topik")
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul Topik") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Text("Status Pembelajaran", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoadmapNodeStatus.entries.forEach { st ->
                FilterChip(
                    selected = status == st,
                    onClick = { status = st },
                    label = { Text(st.label, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }

        OutlinedTextField(
            value = targetDate,
            onValueChange = { targetDate = it },
            label = { Text("Target Tanggal (opsional, yyyy-MM-dd)") },
            placeholder = { Text("2026-12-31") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = summary,
            onValueChange = { summary = it },
            label = { Text("Rangkuman Materi") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Catatan Hasil Pembelajaran") },
            placeholder = { Text("Tulis insight, konsep penting, atau catatan praktik Anda...") },
            minLines = 5,
            modifier = Modifier.fillMaxWidth(),
        )

        // Sub-materi checklist
        Text("Checklist Sub-Materi", style = MaterialTheme.typography.labelLarge)
        checklist.forEachIndexed { idx, entry ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = entry.checked,
                    onCheckedChange = { checked -> checklist[idx] = entry.copy(checked = checked) },
                )
                Text(entry.text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                IconButton(onClick = { checklist.removeAt(idx) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = semantic.mutedText)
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
                label = { Text("Tambah sub-materi") },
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
                Icon(Icons.Rounded.CheckBox, null, modifier = Modifier.size(18.dp))
            }
        }

        // Reference links
        Text("Link Referensi", style = MaterialTheme.typography.labelLarge)
        links.forEachIndexed { idx, link ->
            Surface(
                color = semantic.subtleSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(link, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { links.removeAt(idx) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus Link", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = newLink,
                onValueChange = { newLink = it },
                label = { Text("URL Referensi") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = {
                    if (newLink.isNotBlank()) {
                        links.add(newLink.trim())
                        newLink = ""
                    }
                },
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onDelete) {
                Text("Hapus Topik", color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = {
                    onSave(
                        title,
                        status,
                        summary,
                        notes,
                        links.toList(),
                        checklist.map { it.encode() },
                        targetDate.takeIf { it.isNotBlank() },
                    )
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Simpan Perubahan")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CreateRoadmapDialog(
    folders: List<WorkspaceFolder>,
    initialFolderId: String?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, description: String, folderId: String?, targetDate: String?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf(initialFolderId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Roadmap Baru", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Roadmap") },
                    placeholder = { Text("Contoh: Android Jetpack Compose 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi singkat") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target Selesai (opsional, yyyy-MM-dd)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (folders.isNotEmpty()) {
                    Text("Pilih Folder", style = MaterialTheme.typography.labelMedium)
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
                onClick = { onConfirm(title, description, selectedFolderId, targetDate.takeIf { it.isNotBlank() }) },
                enabled = title.isNotBlank(),
            ) { Text("Buat Kanvas") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun AddRoadmapNodeDialog(
    parentTitle: String?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, summary: String, targetDate: String?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (parentTitle != null) "Sub-Topik untuk '$parentTitle'" else "Tambah Topik Baru",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Topik") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Ringkasan singkat (opsional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target Tanggal (yyyy-MM-dd, opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, summary, targetDate.takeIf { it.isNotBlank() }) },
                enabled = title.isNotBlank(),
            ) { Text("Tambahkan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
