package com.antigravity.musiceq.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioBackground = Color(0xFF0B0E14)
val StudioSurface = Color(0xFF141923)
val StudioSurfaceElevated = Color(0xFF1E2636)
val StudioOutline = Color(0xFF2B3548)
val ElectricCyan = Color(0xFF38BDF8)
val ElectricIndigo = Color(0xFF818CF8)
val ElectricViolet = Color(0xFFA855F7)
val StudioEmerald = Color(0xFF34D399)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val PulseEqColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF04131D),
    primaryContainer = Color(0xFF0C3650),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = ElectricViolet,
    onSecondary = Color(0xFF1C052E),
    secondaryContainer = Color(0xFF32184F),
    onSecondaryContainer = Color(0xFFE9D5FF),
    tertiary = StudioEmerald,
    background = StudioBackground,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = StudioOutline
)

@Composable
fun PulseEqTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PulseEqColorScheme,
        content = content
    )
}
