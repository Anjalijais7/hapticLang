package com.anjali.hapticlang.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HapticDarkColorScheme = darkColorScheme(
    primary = HapticLime,
    onPrimary = HapticNearBlack,
    primaryContainer = HapticNestedSurface,
    onPrimaryContainer = HapticWhite,
    secondary = HapticPillDark,
    onSecondary = HapticWhite,
    secondaryContainer = HapticNestedSurface,
    onSecondaryContainer = HapticWhite,
    tertiary = HapticLime,
    onTertiary = HapticNearBlack,
    tertiaryContainer = HapticNestedSurface,
    onTertiaryContainer = HapticLime,
    background = HapticBackground,
    onBackground = HapticWhite,
    surface = HapticCardBase,
    onSurface = HapticWhite,
    surfaceVariant = HapticNestedSurface,
    onSurfaceVariant = HapticSecondaryText,
    surfaceContainerLowest = HapticBackground,
    surfaceContainerLow = HapticNavBackground,
    surfaceContainer = HapticCardBase,
    surfaceContainerHigh = HapticCardGradientTop,
    surfaceContainerHighest = HapticCardBase,
    outline = HapticBorder,
    outlineVariant = HapticBorder,
    error = HapticError,
    onError = HapticWhite,
    errorContainer = HapticError.copy(alpha = 0.20f),
    onErrorContainer = HapticWhite
)

private val HapticShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun HapticLangTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HapticDarkColorScheme,
        typography = Typography,
        shapes = HapticShapes,
        content = content
    )
}
