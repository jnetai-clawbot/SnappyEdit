package com.jnet.snappyedit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AppBackground = Color(0xFF0F1115)
val AppSurface = Color(0xFF171B22)
val AppCard = Color(0xFF1E242E)
val AppCardAlt = Color(0xFF262E3A)
val AccentPink = Color(0xFFFF6B9D)
val AccentPinkDark = Color(0xFF2A1520)
val AccentCyan = Color(0xFF4DD0E1)
val AccentGold = Color(0xFFFFD54F)
val TextPrimary = Color(0xFFF2F4F8)
val TextSecondary = Color(0xFF9AA4B2)
val ErrorRed = Color(0xFFFF6B6B)

private val SnappyColorScheme = darkColorScheme(
    primary = AccentPink,
    onPrimary = Color(0xFF1A0E13),
    secondary = AccentCyan,
    onSecondary = Color(0xFF062026),
    tertiary = AccentGold,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = AppCard,
    onSurface = TextPrimary,
    surfaceVariant = AppSurface,
    onSurfaceVariant = TextSecondary,
    error = ErrorRed,
    onError = Color.Black
)

@Composable
fun SnappyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SnappyColorScheme,
        content = content
    )
}
