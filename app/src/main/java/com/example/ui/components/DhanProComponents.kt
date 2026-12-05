package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.AppThemeMode
import com.example.ui.theme.LocalDhanProColors

const val DHANPRO_CONTACT_EMAIL = "daniproject110@gmail.com"

fun parseHexColor(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val parsed = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000 or parsed)
            8 -> Color(parsed)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LocalDhanProColors.current.border,
    accentBarColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val semantic = LocalDhanProColors.current
    val shape = RoundedCornerShape(16.dp)
    val resolvedContainer = if (containerColor == MaterialTheme.colorScheme.surface) {
        dhanProGlassContainerColor(containerColor)
    } else {
        containerColor.copy(alpha = if (containerColor.alpha >= 0.99f) 0.94f else containerColor.alpha)
    }
    val cardModifier = if (onClick != null) {
        modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        modifier
    }
    Card(
        modifier = cardModifier,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = resolvedContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, dhanProGlassBorderBrush(baseBorder = borderColor, accent = accentBarColor)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        if (accentBarColor != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(accentBarColor),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .dhanProGlassSheen(isDark = semantic.isDark),
            content = content,
        )
    }
}

@Composable
fun SectionEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalDhanProColors.current.mutedText,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.1.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = color,
        modifier = modifier,
    )
}

@Composable
fun <T> SegmentedPillBar(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "segment",
) {
    val semantic = LocalDhanProColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = dhanProGlassContainerColor(semantic.subtleSurface, alpha = if (semantic.isDark) 0.72f else 0.78f),
        border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.90f else 0.96f) else Color.Transparent,
                    border = if (isSelected) BorderStroke(1.dp, dhanProGlassBorderBrush()) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelect(option) }
                        .testTag("${testTagPrefix}_${labelFor(option).lowercase().replace(" ", "_")}"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else semantic.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeToggleIconButton(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = dhanProGlassContainerColor(semantic.subtleSurface, alpha = if (isDark) 0.74f else 0.80f),
        border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .testTag("theme_toggle_icon_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                contentDescription = if (isDark) "Aktifkan Mode Terang" else "Aktifkan Mode Gelap",
                tint = if (isDark) semantic.warning else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (isDark) "Terang" else "Gelap",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun ThemeModeSelectorRow(
    themeMode: AppThemeMode,
    onSelectMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = dhanProGlassContainerColor(semantic.subtleSurface, alpha = if (semantic.isDark) 0.72f else 0.78f),
        border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AppThemeMode.entries.forEach { mode ->
                val selected = themeMode == mode
                val icon = when (mode) {
                    AppThemeMode.LIGHT -> if (selected) Icons.Rounded.LightMode else Icons.Outlined.LightMode
                    AppThemeMode.DARK -> if (selected) Icons.Rounded.DarkMode else Icons.Outlined.DarkMode
                    AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                }
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) dhanProGlassContainerColor(alpha = if (semantic.isDark) 0.90f else 0.96f) else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, dhanProGlassBorderBrush()) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("theme_mode_${mode.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.label,
                            tint = if (selected) MaterialTheme.colorScheme.primary else semantic.mutedText,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else semantic.mutedText,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = backgroundColor,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun DhanProEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    actionTestTag: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    BentoCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                color = semantic.subtleSurface,
                shape = CircleShape,
                border = BorderStroke(1.dp, semantic.border),
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = semantic.mutedText,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun DhanProLoadingBox(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 2.5.dp,
        )
    }
}

@Composable
fun DhanProErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Kesalahan",
                tint = MaterialTheme.colorScheme.error,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
fun CircularProgressRing(
    progress: Float,
    ringColor: Color,
    trackColor: Color,
    centerLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
    strokeWidth: Dp = 5.dp,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
                    val sweep = clamped * 360f
                    onDrawBehind {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke,
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = stroke,
                        )
                    }
                },
        )
        Text(
            text = centerLabel,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = labelColor,
            maxLines = 1,
        )
    }
}

@Composable
fun MiniBezierSparkline(
    values: List<Float>,
    strokeColor: Color,
    modifier: Modifier = Modifier,
) {
    val safeValues = if (values.size >= 2) values else listOf(0.25f, 0.5f, 0.35f, 0.72f, 0.58f)
    Box(
        modifier = modifier.drawWithCache {
            val maxVal = (safeValues.maxOrNull() ?: 1f).coerceAtLeast(1f)
            val minVal = (safeValues.minOrNull() ?: 0f).coerceAtMost(maxVal - 0.1f)
            val range = (maxVal - minVal).coerceAtLeast(0.1f)
            val padY = 4.dp.toPx()
            val usableH = (size.height - padY * 2).coerceAtLeast(4f)
            val stepX = size.width / (safeValues.size - 1).coerceAtLeast(1)

            val pts = safeValues.mapIndexed { idx, v ->
                val norm = ((v - minVal) / range).coerceIn(0f, 1f)
                Offset(
                    x = idx * stepX,
                    y = padY + usableH * (1f - norm),
                )
            }
            val strokePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    val p0 = pts[i - 1]
                    val p1 = pts[i]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }
            val fillPath = Path().apply {
                addPath(strokePath)
                lineTo(pts.last().x, size.height)
                lineTo(pts.first().x, size.height)
                close()
            }
            val fillBrush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.22f), strokeColor.copy(alpha = 0.0f)),
            )
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            onDrawBehind {
                drawPath(path = fillPath, brush = fillBrush)
                drawPath(path = strokePath, color = strokeColor, style = stroke)
            }
        },
    )
}

@Composable
fun OfflineStatusPill(
    isOnline: Boolean,
    isOfflineLocalMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    val (label, bg, fg, icon) = when {
        !isOnline -> listOf(
            "Offline",
            semantic.warningContainer,
            semantic.warning,
            Icons.Outlined.CloudOff,
        )
        isOfflineLocalMode -> listOf(
            "Lokal",
            semantic.infoContainer,
            semantic.info,
            Icons.Outlined.CloudOff,
        )
        else -> listOf(
            "Sinkron",
            semantic.successContainer,
            semantic.success,
            Icons.Outlined.CloudDone,
        )
    }
    Surface(
        shape = CircleShape,
        color = bg as Color,
        modifier = modifier.testTag("connectivity_status_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon as ImageVector,
                contentDescription = label as String,
                tint = fg as Color,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
            )
        }
    }
}

@Composable
fun DhanProFooter(
    modifier: Modifier = Modifier,
) {
    val semantic = LocalDhanProColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp)
            .testTag("dhanpro_page_footer"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(color = semantic.border)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = dhanProGlassContainerColor(),
            border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dhanProGlassSheen(isDark = semantic.isDark)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionEyebrow(text = "DhanPro • DhanProductivity")
                    Text(
                        text = "Kontak",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText,
                    )
                }

                // Email Row Only
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.subtleSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            try {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:$DHANPRO_CONTACT_EMAIL")
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                clipboard.setText(AnnotatedString(DHANPRO_CONTACT_EMAIL))
                                Toast.makeText(context, "Email disalin: $DHANPRO_CONTACT_EMAIL", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .testTag("footer_email_link"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = "Email",
                            tint = semantic.success,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Email: $DHANPRO_CONTACT_EMAIL",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Kirim Email",
                            tint = semantic.mutedText,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}
