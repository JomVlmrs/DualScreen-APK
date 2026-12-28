package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = TallyCyan,
    onPrimary = TextOnAccent,
    primaryContainer = TallyCyanContainer,
    onPrimaryContainer = TallyCyan,
    secondary = TallyEmerald,
    onSecondary = TextOnAccent,
    secondaryContainer = TallyEmeraldContainer,
    onSecondaryContainer = TallyEmerald,
    tertiary = TallyAmber,
    onTertiary = TextOnAccent,
    tertiaryContainer = TallyAmberContainer,
    onTertiaryContainer = TallyAmber,
    error = TallyRed,
    onError = TextOnRed,
    errorContainer = TallyRedContainer,
    onErrorContainer = TallyRed,
    background = StudioCanvas,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioVoid,
    surfaceContainerLow = StudioCanvas,
    surfaceContainer = StudioSurface,
    surfaceContainerHigh = StudioSurfaceElevated,
    surfaceContainerHighest = StudioSurfaceHighest,
    outline = StudioBorder,
    outlineVariant = StudioBorderSubtle
)

private val MidnightDarkColorScheme = StudioDarkColorScheme.copy(
    background = MidnightBackground,
    surface = MidnightSurface,
    surfaceContainerLowest = MidnightBackground,
    surfaceContainerLow = MidnightBackground,
    surfaceContainer = MidnightSurface
)

val DualScreenShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun DualScreenTheme(
    midnightMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (midnightMode) MidnightDarkColorScheme else StudioDarkColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DualScreenTypography,
        shapes = DualScreenShapes,
        content = content
    )
}
