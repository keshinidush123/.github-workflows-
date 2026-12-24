package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ClipShrinkDarkColorScheme = darkColorScheme(
    primary = SignalCoral,
    onPrimary = Color.White,
    primaryContainer = SignalCoralContainer,
    onPrimaryContainer = OnSignalCoralContainer,
    secondary = ShrinkMint,
    onSecondary = Color(0xFF062522),
    secondaryContainer = ShrinkMintContainer,
    onSecondaryContainer = OnShrinkMintContainer,
    tertiary = StudioAmber,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = StudioAmberContainer,
    onTertiaryContainer = OnStudioAmberContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = SlateHighest,
    surfaceContainerHighest = Color(0xFF2B3749),
    outline = SlateBorder,
    outlineVariant = Color(0xFF1F2A38),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3E0000),
    errorContainer = Color(0xFF471515),
    onErrorContainer = Color(0xFFFFC9C9),
)

private val ClipShrinkLightColorScheme = lightColorScheme(
    primary = LightCoral,
    onPrimary = Color.White,
    primaryContainer = LightCoralContainer,
    onPrimaryContainer = OnLightCoralContainer,
    secondary = LightTeal,
    onSecondary = Color.White,
    secondaryContainer = LightTealContainer,
    onSecondaryContainer = OnLightTealContainer,
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = Color(0xFFF1F5F9),
    surfaceContainer = LightElevated,
    surfaceContainerHigh = LightHighest,
    surfaceContainerHighest = Color(0xFFD6DEE9),
    outline = LightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

val ClipShrinkShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ClipShrinkTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ClipShrinkDarkColorScheme else ClipShrinkLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ClipShrinkTypography,
        shapes = ClipShrinkShapes,
        content = content,
    )
}
