package com.rdp77.qrismon.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Vivid accents; every one keeps >= 4.5:1 contrast with white text. */
internal object QrisColors {
    val Indigo = Color(0xFF4F46E5)
    val Violet = Color(0xFF7C3AED)
    val Sky = Color(0xFF0369A1)
    val Emerald = Color(0xFF047857)
    val Orange = Color(0xFFC2410C)
    val Pink = Color(0xFFBE185D)
    val Slate = Color(0xFF475569)
}

internal val BrandGradient = Brush.horizontalGradient(
    listOf(QrisColors.Indigo, QrisColors.Violet, QrisColors.Pink),
)

/** Accent of the current tab; cards and group headers pick it up. */
internal val LocalAccent = staticCompositionLocalOf { QrisColors.Indigo }

private val ColorScheme = lightColorScheme(
    primary = QrisColors.Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF312E81),
    secondary = QrisColors.Slate,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = QrisColors.Pink,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCE7F3),
    onTertiaryContainer = Color(0xFF831843),
    error = Color(0xFFB91C1C),
    background = Color(0xFFF5F3FF),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDE9FE),
    onSurfaceVariant = Color(0xFF4C4867),
)

@Composable
fun QrismonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ColorScheme,
        content = content,
    )
}
