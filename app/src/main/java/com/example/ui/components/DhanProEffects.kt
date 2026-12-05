package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import com.example.ui.theme.LocalDhanProColors

private const val GRAIN_TILE_SIZE = 128

private object GrainBitmapCache {
    val lightGrainBitmap: ImageBitmap by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createTileableGrainBitmap(isDark = false)
    }
    val darkGrainBitmap: ImageBitmap by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createTileableGrainBitmap(isDark = true)
    }

    private fun createTileableGrainBitmap(isDark: Boolean): ImageBitmap {
        val pixels = IntArray(GRAIN_TILE_SIZE * GRAIN_TILE_SIZE)
        var seed = if (isDark) 0x5A17C391 else 0x3D91E2A7
        for (i in pixels.indices) {
            seed = seed xor (seed shl 13)
            seed = seed xor (seed ushr 17)
            seed = seed xor (seed shl 5)
            val noise = (seed ushr 24) and 0xFF
            // Subtle paper/mineral micro-grain: alternating light & shadow specks with low opacity
            val alpha = when {
                noise < 44 -> if (isDark) 18 else 14
                noise > 212 -> if (isDark) 24 else 18
                else -> 0
            }
            val tone = if (noise > 128) {
                if (isDark) 255 else 250
            } else {
                if (isDark) 0 else 18
            }
            pixels[i] = (alpha shl 24) or (tone shl 16) or (tone shl 8) or tone
        }
        return Bitmap.createBitmap(
            pixels,
            GRAIN_TILE_SIZE,
            GRAIN_TILE_SIZE,
            Bitmap.Config.ARGB_8888,
        ).asImageBitmap()
    }
}

@Composable
fun rememberGrainBrush(isDark: Boolean): ShaderBrush {
    return remember(isDark) {
        val bmp = if (isDark) GrainBitmapCache.darkGrainBitmap else GrainBitmapCache.lightGrainBitmap
        ShaderBrush(
            ImageShader(
                image = bmp,
                tileModeX = TileMode.Repeated,
                tileModeY = TileMode.Repeated,
            )
        )
    }
}

/**
 * Adds a zero-allocation, GPU-tiled monochrome film/paper grain texture overlay.
 */
@Composable
fun Modifier.dhanProGrainOverlay(
    isDark: Boolean = LocalDhanProColors.current.isDark,
    alpha: Float = if (isDark) 0.72f else 0.65f,
): Modifier {
    val brush = rememberGrainBrush(isDark)
    return this.drawWithCache {
        onDrawWithContent {
            drawContent()
            drawRect(brush = brush, alpha = alpha.coerceIn(0f, 1f))
        }
    }
}

/**
 * Frosted glass container background color that preserves crisp text contrast
 * while letting the ambient tinted backdrop shine subtly through.
 */
@Composable
fun dhanProGlassContainerColor(
    baseColor: Color = MaterialTheme.colorScheme.surface,
    alpha: Float? = null,
): Color {
    val isDark = LocalDhanProColors.current.isDark
    val targetAlpha = alpha ?: if (isDark) 0.78f else 0.84f
    return baseColor.copy(alpha = targetAlpha)
}

/**
 * Specular vertical rim gradient border for frosted glass cards and floating bars.
 */
@Composable
fun dhanProGlassBorderBrush(
    baseBorder: Color = LocalDhanProColors.current.border,
    accent: Color? = null,
): Brush {
    val isDark = LocalDhanProColors.current.isDark
    val topSpecular = if (accent != null) {
        accent.copy(alpha = if (isDark) 0.42f else 0.45f)
    } else {
        Color.White.copy(alpha = if (isDark) 0.22f else 0.88f)
    }
    val bottomEdge = baseBorder.copy(alpha = if (isDark) 0.68f else 0.86f)
    return remember(isDark, baseBorder, accent) {
        Brush.verticalGradient(colors = listOf(topSpecular, bottomEdge))
    }
}

/**
 * Draws an internal top-rim specular sheen + subtle micro-grain directly in one cached draw pass,
 * giving cards & toolbars a clean glassmorphism finish without Modifier.blur() scroll lag.
 */
@Composable
fun Modifier.dhanProGlassSheen(
    isDark: Boolean = LocalDhanProColors.current.isDark,
    grainAlpha: Float = if (isDark) 0.42f else 0.38f,
): Modifier {
    val grainBrush = rememberGrainBrush(isDark)
    val sheenTop = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.50f)
    val sheenMid = Color.Transparent
    return this.drawWithCache {
        val sheenBrush = Brush.verticalGradient(
            colors = listOf(sheenTop, sheenMid),
            startY = 0f,
            endY = (size.height * 0.48f).coerceAtLeast(1f),
        )
        onDrawWithContent {
            drawRect(brush = sheenBrush)
            drawContent()
            if (grainAlpha > 0f) {
                drawRect(brush = grainBrush, alpha = grainAlpha)
            }
        }
    }
}

/**
 * Atmospheric tinted backdrop with soft ambient gradients and tactile grain texture.
 * Rendered once behind transparent Scaffolds so translucent glass surfaces carry depth
 * without causing GPU blur overdraw during scrolling.
 */
@Composable
fun DhanProAmbientBackground(
    isDark: Boolean = LocalDhanProColors.current.isDark,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val baseBg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val grainBrush = rememberGrainBrush(isDark)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .drawWithCache {
                val topGlow = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (isDark) 0.19f else 0.13f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.08f),
                    radius = (size.maxDimension * 0.62f).coerceAtLeast(1f),
                )
                val midGlow = Brush.radialGradient(
                    colors = listOf(
                        secondary.copy(alpha = if (isDark) 0.12f else 0.09f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.90f, size.height * 0.34f),
                    radius = (size.maxDimension * 0.56f).coerceAtLeast(1f),
                )
                val bottomGlow = Brush.radialGradient(
                    colors = listOf(
                        tertiary.copy(alpha = if (isDark) 0.08f else 0.06f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.32f, size.height * 0.88f),
                    radius = (size.maxDimension * 0.52f).coerceAtLeast(1f),
                )
                val grainStrength = if (isDark) 0.78f else 0.68f
                onDrawBehind {
                    drawRect(brush = topGlow)
                    drawRect(brush = midGlow)
                    drawRect(brush = bottomGlow)
                    drawRect(brush = grainBrush, alpha = grainStrength)
                }
            },
        content = content,
    )
}
