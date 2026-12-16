package com.muzrc.screencopy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0E1117)
val SurfaceDark = Color(0xFF161C26)
val SurfaceElevated = Color(0xFF1E2634)
val OutlineSubtle = Color(0xFF2D3748)

val RecordRed = Color(0xFFEF4444)
val RecordRedDark = Color(0xFFB91C1C)
val AccentBlue = Color(0xFF38BDF8)
val AccentGreen = Color(0xFF22C55E)
val AccentAmber = Color(0xFFF59E0B)

val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val ScreenCopyDarkColors = darkColorScheme(
    primary = RecordRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF451218),
    onPrimaryContainer = Color(0xFFFECACA),
    secondary = AccentBlue,
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF12324A),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = AccentGreen,
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF123823),
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

@Composable
fun ScreenCopyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ScreenCopyDarkColors,
        content = content
    )
}
