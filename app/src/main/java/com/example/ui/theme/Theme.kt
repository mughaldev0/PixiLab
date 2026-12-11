package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PixiMonochromeColorScheme = darkColorScheme(
    primary = PixiPureWhite,
    onPrimary = PixiPitchBlack,
    primaryContainer = PixiObsidianElevated,
    onPrimaryContainer = PixiPureWhite,
    secondary = PixiSecondarySilver,
    onSecondary = PixiPitchBlack,
    secondaryContainer = PixiObsidian,
    onSecondaryContainer = PixiPureWhite,
    tertiary = PixiPureWhite,
    onTertiary = PixiPitchBlack,
    background = PixiPitchBlack,
    onBackground = PixiPureWhite,
    surface = PixiObsidian,
    onSurface = PixiPureWhite,
    surfaceVariant = PixiObsidianElevated,
    onSurfaceVariant = PixiSecondarySilver,
    outline = PixiBorderHairline,
    outlineVariant = PixiBorderHairline,
    error = PixiRecordingRed,
    onError = PixiPureWhite
)

private val PixiMonolithicShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun PixiZeroTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PixiMonochromeColorScheme,
        typography = PixiTypography,
        shapes = PixiMonolithicShapes,
        content = content
    )
}
