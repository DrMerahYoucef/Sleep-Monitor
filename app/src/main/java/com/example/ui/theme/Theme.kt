package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SleepMonitorOledColorScheme = darkColorScheme(
    primary = IndigoPeriwinkle,
    onPrimary = OledBlack,
    primaryContainer = IndigoDeep,
    onPrimaryContainer = IndigoMist,
    secondary = IndigoPrimary,
    onSecondary = TextPrimary,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = IndigoMist,
    tertiary = StageRem,
    onTertiary = OledBlack,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = SurfaceObsidian,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = OledBlack,
    surfaceContainerLow = SurfaceObsidian,
    surfaceContainer = SurfaceCard,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceHighest,
    outline = SurfaceOutline,
    outlineVariant = SurfaceOutlineSubtle,
    error = StatusAlert,
    onError = OledBlack,
)

private val SleepMonitorShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SleepMonitorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SleepMonitorOledColorScheme,
        typography = Typography,
        shapes = SleepMonitorShapes,
        content = content,
    )
}
