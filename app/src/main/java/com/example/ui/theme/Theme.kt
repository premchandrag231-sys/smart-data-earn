package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BlackGoldColors = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = GoldOnPrimary,
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldOnContainer,
    secondary = ChampagneSecondary,
    onSecondary = ChampagneOnSecondary,
    secondaryContainer = ChampagneContainer,
    onSecondaryContainer = ChampagneOnContainer,
    tertiary = BronzeTertiary,
    onTertiary = Color(0xFF1B1203),
    background = ObsidianBackground,
    onBackground = ObsidianOnSurface,
    surface = ObsidianSurface,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianOnSurfaceVariant,
    outline = ObsidianOutline,
    error = StatusRed,
    onError = Color(0xFF2B0707),
    errorContainer = StatusRedContainerDark,
    onErrorContainer = Color(0xFFFFCCCC)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SmartDataEarnTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    // Always render the requested premium obsidian black & metallic gold palette
    MaterialTheme(
        colorScheme = BlackGoldColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
