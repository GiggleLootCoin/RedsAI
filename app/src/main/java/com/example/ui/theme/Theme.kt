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
    secondary = SilverText,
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

// Modern generous flagship geometry
val RedsAiShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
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
