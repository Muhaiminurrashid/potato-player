package com.personal.musicplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BackgroundDark = Color(0xFF0A0A0D)
val SurfaceDark = Color(0xFF141418)
val SurfaceElevated = Color(0xFF1E1E24)
val PrimaryAccent = Color(0xFF1ED760) // Spotify-inspired crisp accent
val SecondaryAccent = Color(0xFFFF4E45) // YT Music-inspired highlight
val TextPrimary = Color(0xFFF5F5F7)
val TextSecondary = Color(0xFFA0A0AC)
val DividerSubtle = Color(0xFF26262E)

private val AppDarkColorScheme = darkColorScheme(
    primary = PrimaryAccent,
    onPrimary = Color(0xFF07130B),
    secondary = SecondaryAccent,
    onSecondary = Color.White,
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = DividerSubtle
)

@Composable
fun OfflineMusicPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppDarkColorScheme,
        content = content
    )
}
