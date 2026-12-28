package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SkylightShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

private val SkylightColorScheme = darkColorScheme(
    primary = RainBlue,
    onPrimary = Color.White,
    primaryContainer = RainBlue.copy(alpha = 0.24f),
    onPrimaryContainer = OnSkyPrimary,
    secondary = SolarAmber,
    onSecondary = SkyDeepMidnight,
    secondaryContainer = SkyTwilightBlue,
    onSecondaryContainer = OnSkyPrimary,
    tertiary = StormViolet,
    background = SkyDeepMidnight,
    onBackground = OnSkyPrimary,
    surface = SkyTwilightBlue,
    onSurface = OnSkyPrimary,
    surfaceVariant = Color(0xFF1A3158),
    onSurfaceVariant = OnSkySecondary,
    outline = GlassCardStroke,
    outlineVariant = Color(0x26FFFFFF),
)

@Composable
fun SkylightTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SkylightColorScheme,
        typography = AppTypography,
        shapes = SkylightShapes,
        content = content,
    )
}
