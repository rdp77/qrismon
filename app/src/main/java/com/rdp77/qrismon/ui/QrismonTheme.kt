package com.rdp77.qrismon.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/**
 * Commuter-line palette: a navy station board, the red route line, and signal colours.
 * Each colour has one job so a state never has to be guessed.
 */
internal object Line {
    /** Station-board navy: top bar and status board. */
    val Board = Color(0xFF0E1A2B)
    /** Secondary text on the board. */
    val BoardMuted = Color(0xFFA9B6CA)
    /** The payment route line, used only for the route and the selected tab. */
    val Route = Color(0xFFC8232C)
    val RouteTint = Color(0xFFFBE3E4)
    /** Status lamps on the navy board; brighter than [Ok]/[Attention] so they read on dark. */
    val LampOn = Color(0xFF3CCB6A)
    val LampWait = Color(0xFFFFB547)
    /** Heartbeat runs on its own line. */
    val Heartbeat = Color(0xFF2B59C3)
    val Ok = Color(0xFF1B7F3A)
    /** Needs attention but nothing is lost yet. */
    val Attention = Color(0xFFA15C00)
    val AttentionTint = Color(0xFFFFEFD2)
    /** A station that is out of service (paused). */
    val Closed = Color(0xFF8A94A6)
    val Ink = Color(0xFF0E1A2B)
    val InkMuted = Color(0xFF4F5B70)
    val Ground = Color(0xFFF1F3F7)
}

private val ColorScheme = lightColorScheme(
    // Controls wear the board navy; the red stays on the route so it never reads as an error.
    primary = Line.Board,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE3EF),
    onPrimaryContainer = Line.Board,
    secondary = Line.InkMuted,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E7EF),
    onSecondaryContainer = Line.Ink,
    tertiary = Line.Attention,
    onTertiary = Color.White,
    tertiaryContainer = Line.AttentionTint,
    onTertiaryContainer = Color(0xFF4A2A00),
    error = Color(0xFFB3261E),
    background = Line.Ground,
    onBackground = Line.Ink,
    surface = Color.White,
    onSurface = Line.Ink,
    surfaceVariant = Color(0xFFE6EAF0),
    onSurfaceVariant = Line.InkMuted,
    outline = Color(0xFFC3CAD6),
    outlineVariant = Color(0xFFDCE1E9),
    // Sheets, dialogs and menus read these; unset they fall back to Material's lavender baseline.
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE6EAF0),
    surfaceTint = Line.Board,
)

/** Station signage: headings are heavy, amounts tight; body stays default Roboto. */
private val Base = Typography()
private val QrismonTypography = Base.copy(
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.Bold),
)

@Composable
fun QrismonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ColorScheme,
        typography = QrismonTypography,
        content = content,
    )
}
