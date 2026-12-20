package com.prayertimes.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PrayerColors {
    val Emerald = Color(0xFF10B981)
    val EmeraldBright = Color(0xFF34D399)
    val EmeraldDark = Color(0xFF0B7A58)
    val Amber = Color(0xFFF59E0B)
    val AmberBright = Color(0xFFFBBF24)
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF052E1E),
    primaryContainer = Color(0xFF133329),
    onPrimaryContainer = Color(0xFF6EE7B7),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF3B2500),
    background = Color(0xFF0E1412),
    onBackground = Color(0xFFEDF3F0),
    surface = Color(0xFF161F1C),
    onSurface = Color(0xFFEDF3F0),
    surfaceVariant = Color(0xFF1E2B27),
    onSurfaceVariant = Color(0xFF9AB0A7),
    outline = Color(0xFF283833)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B7A58),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F2E6),
    onPrimaryContainer = Color(0xFF064E38),
    secondary = Color(0xFFB45309),
    onSecondary = Color.White,
    background = Color(0xFFF4F7F5),
    onBackground = Color(0xFF111815),
    surface = Color.White,
    onSurface = Color(0xFF111815),
    surfaceVariant = Color(0xFFE8EFEB),
    onSurfaceVariant = Color(0xFF52635C),
    outline = Color(0xFFD3DFD8)
)

@Composable
fun PrayerTimesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
