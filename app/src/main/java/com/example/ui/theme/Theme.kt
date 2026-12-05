package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DhanProSemanticColors(
    val isDark: Boolean,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val border: Color,
    val mutedText: Color,
    val subtleSurface: Color,
    val elevatedSurface: Color,
)

val LocalDhanProColors = staticCompositionLocalOf {
    DhanProSemanticColors(
        isDark = false,
        success = EmeraldMint,
        successContainer = EmeraldSoft,
        warning = WarmAmber,
        warningContainer = AmberSoft,
        info = SkyInfo,
        infoContainer = SkySoft,
        border = BorderSlate,
        mutedText = SlateMuted,
        subtleSurface = SurfaceSubtle,
        elevatedSurface = SurfaceElevated,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = DeepIndigo,
    onPrimary = Color.White,
    primaryContainer = IndigoSoft,
    onPrimaryContainer = IndigoDark,
    secondary = EmeraldMint,
    onSecondary = Color.White,
    secondaryContainer = EmeraldSoft,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = WarmAmber,
    onTertiary = Color.White,
    tertiaryContainer = AmberSoft,
    onTertiaryContainer = Color(0xFF92400E),
    background = SoftAlabaster,
    onBackground = SlateDark,
    surface = SurfaceWhite,
    onSurface = SlateDark,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = SlateMuted,
    outline = BorderSlate,
    outlineVariant = Color(0xFFEAECEF),
    error = RoseAlert,
    onError = Color.White,
    errorContainer = RoseSoft,
    onErrorContainer = Color(0xFF991B1B),
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoLight,
    onPrimary = Color(0xFF14113B),
    primaryContainer = DarkIndigoContainer,
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF022C22),
    secondaryContainer = Color(0xFF083B2E),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF422006),
    tertiaryContainer = Color(0xFF47270A),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = DarkBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = DarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = SlateLight,
    outline = DarkBorder,
    outlineVariant = DarkSurfaceVariant,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF541818),
    onErrorContainer = Color(0xFFFEE2E2),
)

val DhanProShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun DhanProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        DhanProSemanticColors(
            isDark = true,
            success = Color(0xFF34D399),
            successContainer = Color(0xFF0B3529),
            warning = Color(0xFFFBBF24),
            warningContainer = Color(0xFF42270B),
            info = Color(0xFF38BDF8),
            infoContainer = Color(0xFF0D2F45),
            border = DarkBorder,
            mutedText = SlateLight,
            subtleSurface = DarkSurfaceVariant,
            elevatedSurface = DarkSurfaceElevated,
        )
    } else {
        DhanProSemanticColors(
            isDark = false,
            success = EmeraldMint,
            successContainer = EmeraldSoft,
            warning = WarmAmber,
            warningContainer = AmberSoft,
            info = SkyInfo,
            infoContainer = SkySoft,
            border = BorderSlate,
            mutedText = SlateMuted,
            subtleSurface = SurfaceSubtle,
            elevatedSurface = SurfaceElevated,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DhanProTypography,
        shapes = DhanProShapes,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colorScheme.onBackground,
            LocalDhanProColors provides semanticColors,
        ) {
            content()
        }
    }
}
