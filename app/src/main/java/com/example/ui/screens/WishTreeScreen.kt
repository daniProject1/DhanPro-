package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.UiState
import com.example.data.model.PersonalWish
import com.example.ui.components.BentoCard
import com.example.ui.components.DhanProEmptyState
import com.example.ui.components.DhanProErrorBanner
import com.example.ui.components.DhanProFooter
import com.example.ui.components.DhanProLoadingBox
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.SegmentedPillBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.dhanProGlassBorderBrush
import com.example.ui.components.dhanProGlassContainerColor
import com.example.ui.components.dhanProGrainOverlay
import com.example.ui.theme.LocalDhanProColors

private enum class WishViewMode(val label: String) {
    TREE("Tampilan Pohon"),
    GRID("Daftar Target"),
}

private val DefaultLeafSlots = listOf(
    0.50 to 0.16,
    0.32 to 0.25,
    0.68 to 0.24,
    0.22 to 0.39,
    0.44 to 0.34,
    0.58 to 0.33,
    0.78 to 0.38,
    0.34 to 0.49,
    0.66 to 0.48,
    0.50 to 0.44,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WishTreeScreen(
    wishesState: UiState<List<PersonalWish>>,
    onCreateWish: (title: String, description: String, category: String, targetDate: String?, posX: Double, posY: Double) -> Unit,
    onToggleAchieved: (wishId: String, achieved: Boolean) -> Unit,
    onAddReflection: (PersonalWish, String) -> Unit,
    onDeleteWish: (String) -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val wishes = (wishesState as? UiState.Success)?.data.orEmpty()
    var viewMode by remember { mutableStateOf(WishViewMode.TREE) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedWishId by remember { mutableStateOf<String?>(null) }

    val achievedCount = remember(wishes) { wishes.count { it.achieved } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "wish_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    SectionEyebrow(text = "Aspirasi & Doa Pribadi")
                    Text("Pohon Harapan", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "100% privat • $achievedCount/${wishes.size} harapan telah tercapai",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_wish_button"),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Gantung Harapan")
                }
            }
        }

        // Switch Tree vs Grid
        item(key = "wish_mode_switch", contentType = "mode_switch") {
            SegmentedPillBar(
                options = WishViewMode.entries,
                selected = viewMode,
                labelFor = { it.label },
                onSelect = { viewMode = it },
                testTagPrefix = "wish_mode",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val err = (wishesState as? UiState.Error)?.message
        if (err != null) {
            item(key = "wish_error", contentType = "error") { DhanProErrorBanner(err) }
        }

        if (wishesState is UiState.Loading && wishes.isEmpty()) {
            item(key = "wish_loading", contentType = "loading") { DhanProLoadingBox() }
        } else if (viewMode == WishViewMode.TREE) {
            item(key = "wish_tree_canvas", contentType = "wish_tree") {
                val skyColors = if (semantic.isDark) {
                    listOf(
                        Color(0xFF0A1428),
                        Color(0xFF0E1D2F),
                        Color(0xFF09241C),
                    )
                } else {
                    listOf(
                        Color(0xFFF0F9FF),
                        Color(0xFFF8FAFC),
                        Color(0xFFECFDF5).copy(alpha = 0.55f),
                    )
                }
                val trunkColor = if (semantic.isDark) Color(0xFF8D6342) else Color(0xFF785233)

                BentoCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(460.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(colors = skyColors)),
                    ) {
                        val density = LocalDensity.current
                        val wPx = with(density) { maxWidth.toPx() }
                        val hPx = with(density) { maxHeight.toPx() }
                        val leafHalfWPx = with(density) { 58.dp.toPx() }
                        val leafHalfHPx = with(density) { 20.dp.toPx() }
                        val successColor = semantic.success

                        // Cached Aesthetic Tree Canvas + subtle film grain (zero Path allocation per frame)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .dhanProGrainOverlay(isDark = semantic.isDark, alpha = 0.28f)
                                .drawWithCache {
                                    val cx = size.width / 2f
                                    val groundY = size.height * 0.90f
                                    val starRadius = 1.5.dp.toPx()
                                    val stars = if (semantic.isDark) {
                                        listOf(
                                            Offset(size.width * 0.15f, size.height * 0.14f),
                                            Offset(size.width * 0.28f, size.height * 0.09f),
                                            Offset(size.width * 0.72f, size.height * 0.12f),
                                            Offset(size.width * 0.86f, size.height * 0.19f),
                                            Offset(size.width * 0.12f, size.height * 0.34f),
                                            Offset(size.width * 0.90f, size.height * 0.32f),
                                        )
                                    } else {
                                        emptyList()
                                    }
                                    val starColor = Color.White.copy(alpha = 0.35f)
                                    val moundTopLeft = Offset(cx - size.width * 0.36f, groundY - 14.dp.toPx())
                                    val moundSize = androidx.compose.ui.geometry.Size(size.width * 0.72f, 28.dp.toPx())
                                    val moundColor = successColor.copy(alpha = if (semantic.isDark) 0.20f else 0.16f)

                                    val canopyMain = Offset(cx, size.height * 0.33f)
                                    val canopyLeft = Offset(cx - size.width * 0.18f, size.height * 0.40f)
                                    val canopyRight = Offset(cx + size.width * 0.18f, size.height * 0.39f)
                                    val canopyColorMain = successColor.copy(alpha = 0.12f)
                                    val canopyColorSide = Color(0xFF34D399).copy(alpha = 0.10f)

                                    val trunkPath = Path().apply {
                                        moveTo(cx - 18.dp.toPx(), groundY)
                                        quadraticTo(cx - 8.dp.toPx(), size.height * 0.65f, cx - 7.dp.toPx(), size.height * 0.48f)
                                        lineTo(cx + 7.dp.toPx(), size.height * 0.48f)
                                        quadraticTo(cx + 8.dp.toPx(), size.height * 0.65f, cx + 18.dp.toPx(), groundY)
                                        close()
                                    }
                                    val branchStroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                    val thinStroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                                    val leftBranch = Path().apply {
                                        moveTo(cx, size.height * 0.56f)
                                        quadraticTo(cx - size.width * 0.14f, size.height * 0.45f, cx - size.width * 0.28f, size.height * 0.37f)
                                    }
                                    val rightBranch = Path().apply {
                                        moveTo(cx, size.height * 0.53f)
                                        quadraticTo(cx + size.width * 0.15f, size.height * 0.43f, cx + size.width * 0.28f, size.height * 0.36f)
                                    }
                                    val topBranch = Path().apply {
                                        moveTo(cx, size.height * 0.50f)
                                        quadraticTo(cx - 8.dp.toPx(), size.height * 0.32f, cx, size.height * 0.18f)
                                    }
                                    val upperLeft = Path().apply {
                                        moveTo(cx - size.width * 0.06f, size.height * 0.38f)
                                        quadraticTo(cx - size.width * 0.15f, size.height * 0.29f, cx - size.width * 0.18f, size.height * 0.24f)
                                    }
                                    val upperRight = Path().apply {
                                        moveTo(cx + size.width * 0.06f, size.height * 0.36f)
                                        quadraticTo(cx + size.width * 0.15f, size.height * 0.28f, cx + size.width * 0.18f, size.height * 0.23f)
                                    }

                                    onDrawBehind {
                                        for (pos in stars) {
                                            drawCircle(color = starColor, radius = starRadius, center = pos)
                                        }
                                        drawOval(color = moundColor, topLeft = moundTopLeft, size = moundSize)
                                        drawCircle(color = canopyColorMain, radius = size.minDimension * 0.30f, center = canopyMain)
                                        drawCircle(color = canopyColorSide, radius = size.minDimension * 0.22f, center = canopyLeft)
                                        drawCircle(color = canopyColorSide, radius = size.minDimension * 0.22f, center = canopyRight)
                                        drawPath(trunkPath, color = trunkColor)
                                        drawPath(leftBranch, trunkColor, style = branchStroke)
                                        drawPath(rightBranch, trunkColor, style = branchStroke)
                                        drawPath(topBranch, trunkColor, style = branchStroke)
                                        drawPath(upperLeft, trunkColor, style = thinStroke)
                                        drawPath(upperRight, trunkColor, style = thinStroke)
                                    }
                                },
                        )

                        // Legend pill at top
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusPillBadge(
                                text = "Sedang Diusahakan",
                                textColor = semantic.warning,
                                backgroundColor = semantic.warningContainer,
                            )
                            StatusPillBadge(
                                text = "Sudah Tercapai",
                                textColor = semantic.success,
                                backgroundColor = semantic.successContainer,
                            )
                        }

                        if (wishes.isEmpty()) {
                            Surface(
                                color = dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.80f else 0.88f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text("Pohon Harapan Anda Masih Kosong", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Gantung daun harapan, target hidup, atau doa pribadi pertama Anda di pohon ini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.mutedText,
                                    )
                                }
                            }
                        } else {
                            wishes.forEachIndexed { idx, wish ->
                                val leafColor = if (wish.achieved) semantic.success else semantic.warning
                                val slot = DefaultLeafSlots[idx % DefaultLeafSlots.size]
                                val px = ((wish.posX.takeIf { it in 0.1..0.9 } ?: slot.first) * wPx).toFloat()
                                val py = ((wish.posY.takeIf { it in 0.12..0.75 } ?: slot.second) * hPx).toFloat()

                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 20.dp,
                                        topEnd = 4.dp,
                                        bottomStart = 4.dp,
                                        bottomEnd = 20.dp,
                                    ),
                                    color = leafColor,
                                    shadowElevation = 3.dp,
                                    modifier = Modifier
                                        .graphicsLayer {
                                            translationX = px - leafHalfWPx
                                            translationY = py - leafHalfHPx
                                        }
                                        .width(116.dp)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 20.dp,
                                                topEnd = 4.dp,
                                                bottomStart = 4.dp,
                                                bottomEnd = 20.dp,
                                            )
                                        )
                                        .clickable { selectedWishId = wish.id }
                                        .testTag("wish_leaf_${wish.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (wish.achieved) Icons.Rounded.CheckCircle else Icons.Rounded.Eco,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = wish.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (wishes.isEmpty()) {
                item(key = "wish_empty", contentType = "empty") {
                    DhanProEmptyState(
                        icon = Icons.Rounded.Park,
                        title = "Belum ada harapan tersimpan",
                        subtitle = "Mulai gantung target hidup dan doa pribadi Anda.",
                        actionLabel = "+ Gantung Harapan Baru",
                        onAction = { showCreateDialog = true },
                    )
                }
            } else {
                items(
                    items = wishes,
                    key = { it.id },
                    contentType = { "wish_card" },
                ) { wish ->
                    val leafColor = if (wish.achieved) semantic.success else semantic.warning
                    val leafBg = if (wish.achieved) semantic.successContainer else semantic.warningContainer

                    BentoCard(
                        onClick = { selectedWishId = wish.id },
                        accentBarColor = leafColor,
                        modifier = Modifier.fillMaxWidth(),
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
                                StatusPillBadge(
                                    text = if (wish.achieved) "Sudah Tercapai" else "Sedang Diusahakan",
                                    textColor = leafColor,
                                    backgroundColor = leafBg,
                                )
                                StatusPillBadge(
                                    text = wish.category,
                                    textColor = MaterialTheme.colorScheme.primary,
                                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                )
                            }
                            Text(wish.title, style = MaterialTheme.typography.titleMedium)
                            if (wish.description.isNotBlank()) {
                                Text(
                                    text = wish.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.mutedText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!wish.targetDate.isNullOrBlank()) {
                                Text(
                                    text = "Target: ${wish.targetDate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "wish_footer", contentType = "footer") {
            DhanProFooter()
        }
    }

    if (showCreateDialog) {
        CreateWishDialog(
            nextSlotIndex = wishes.size,
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, desc, category, targetDate, x, y ->
                showCreateDialog = false
                onCreateWish(title, desc, category, targetDate, x, y)
            },
        )
    }

    val selectedWish = wishes.firstOrNull { it.id == selectedWishId }
    if (selectedWish != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedWishId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            WishDetailSheet(
                wish = selectedWish,
                onToggleAchieved = { onToggleAchieved(selectedWish.id, !selectedWish.achieved) },
                onAddReflection = { text -> onAddReflection(selectedWish, text) },
                onDelete = {
                    selectedWishId = null
                    onDeleteWish(selectedWish.id)
                },
            )
        }
    }
}

@Composable
private fun WishDetailSheet(
    wish: PersonalWish,
    onToggleAchieved: () -> Unit,
    onAddReflection: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val semantic = LocalDhanProColors.current
    var reflectionInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPillBadge(
                text = if (wish.achieved) "Sudah Tercapai" else "Sedang Diusahakan",
                textColor = if (wish.achieved) semantic.success else semantic.warning,
                backgroundColor = if (wish.achieved) semantic.successContainer else semantic.warningContainer,
            )
            StatusPillBadge(
                text = wish.category,
                textColor = MaterialTheme.colorScheme.primary,
                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
            )
        }

        Text(wish.title, style = MaterialTheme.typography.headlineSmall)
        if (!wish.targetDate.isNullOrBlank()) {
            Text("Target Tanggal: ${wish.targetDate}", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
        }
        if (wish.description.isNotBlank()) {
            Text(wish.description, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = onToggleAchieved,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (wish.achieved) semantic.warning else semantic.success
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wish_toggle_achieved_button"),
        ) {
            Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (wish.achieved) "Tandai Masih Diusahakan" else "Tandai Tercapai!")
        }

        HorizontalDivider(color = semantic.border)
        Text("Refleksi & Langkah Pencapaian Pribadi", style = MaterialTheme.typography.titleSmall)

        if (wish.reflections.isEmpty()) {
            Text(
                "Belum ada catatan refleksi. Tambahkan langkah kecil atau rasa syukur Anda.",
                style = MaterialTheme.typography.bodySmall,
                color = semantic.mutedText,
            )
        } else {
            wish.reflections.forEach { r ->
                Surface(
                    color = semantic.subtleSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "• $r",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = reflectionInput,
                onValueChange = { reflectionInput = it },
                label = { Text("Tulis refleksi / progres...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = {
                    if (reflectionInput.isNotBlank()) {
                        onAddReflection(reflectionInput)
                        reflectionInput = ""
                    }
                },
                enabled = reflectionInput.isNotBlank(),
            ) {
                Text("Tambah")
            }
        }

        TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.End)) {
            Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Hapus Harapan", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun CreateWishDialog(
    nextSlotIndex: Int,
    onDismiss: () -> Unit,
    onConfirm: (title: String, desc: String, category: String, targetDate: String?, x: Double, y: Double) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Impian") }
    var targetDate by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gantung Harapan Baru", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Harapan / Target") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Cerita / Doa Pribadi") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori (Karier, Belajar, Ibadah, dll)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target Tanggal (opsional, yyyy-MM-dd)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val slot = DefaultLeafSlots[nextSlotIndex % DefaultLeafSlots.size]
                    onConfirm(title, description, category, targetDate.takeIf { it.isNotBlank() }, slot.first, slot.second)
                },
                enabled = title.isNotBlank(),
            ) { Text("Gantung Daun") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
