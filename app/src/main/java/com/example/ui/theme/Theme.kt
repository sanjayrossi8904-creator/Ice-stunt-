package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GlacierVoltColorScheme = darkColorScheme(
    primary = GlacierCyan,
    onPrimary = ArcticVoid,
    primaryContainer = GlacierCyanDim,
    onPrimaryContainer = GlacierIce,
    secondary = NitroAmber,
    onSecondary = ArcticVoid,
    secondaryContainer = NitroAmberDark,
    onSecondaryContainer = NitroAmber,
    tertiary = AuroraEmerald,
    onTertiary = ArcticVoid,
    tertiaryContainer = AuroraEmeraldDark,
    onTertiaryContainer = AuroraEmerald,
    background = ArcticVoid,
    onBackground = FrostText,
    surface = ArcticDeep,
    onSurface = FrostText,
    surfaceVariant = ArcticSurface,
    onSurfaceVariant = FrostTextMuted,
    surfaceContainerLowest = ArcticVoid,
    surfaceContainerLow = ArcticDeep,
    surfaceContainer = ArcticSurface,
    surfaceContainerHigh = ArcticSurfaceHigh,
    surfaceContainerHighest = ArcticSurfaceHigh,
    outline = ArcticBorder,
    outlineVariant = ArcticBorder.copy(alpha = 0.6f),
    error = HazardCoral,
    onError = ArcticVoid,
    errorContainer = HazardCoralDark,
    onErrorContainer = HazardCoral,
)

private val EsportsShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun IceSkatingRushTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = GlacierVoltColorScheme,
        typography = AppTypography,
        shapes = EsportsShapes,
        content = content,
    )
}
