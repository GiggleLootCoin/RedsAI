package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RedsDarkColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = OnCrimsonContainer,
    secondary = AshText,
    onSecondary = ObsidianBlack,
    secondaryContainer = GraphiteElevated,
    onSecondaryContainer = PlatinumText,
    tertiary = CrimsonHover,
    onTertiary = Color.White,
    tertiaryContainer = GraphiteHighest,
    onTertiaryContainer = PlatinumText,
    background = ObsidianBlack,
    onBackground = PlatinumText,
    surface = GraphiteDeep,
    onSurface = PlatinumText,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = AshText,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = GraphiteDeep,
    surfaceContainer = GraphiteSurface,
    surfaceContainerHigh = GraphiteElevated,
    surfaceContainerHighest = GraphiteHighest,
    outline = GraphiteOutline,
    outlineVariant = GraphiteOutlineStrong,
    error = ErrorCrimson,
    onError = ObsidianBlack,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnCrimsonContainer,
)

val RedsAiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun RedsAiTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RedsDarkColorScheme,
        typography = RedsAiTypography,
        shapes = RedsAiShapes,
        content = content,
    )
}
