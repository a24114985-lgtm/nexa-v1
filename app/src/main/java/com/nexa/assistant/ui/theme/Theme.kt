package com.nexa.assistant.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val NexaCyan = Color(0xFF22D3EE)
val NexaBlue = Color(0xFF3B82F6)
val NexaViolet = Color(0xFF7C4DFF)
val NexaNight = Color(0xFF0B1020)

private val DarkScheme = darkColorScheme(
    primary = NexaCyan,
    onPrimary = Color(0xFF00363D),
    primaryContainer = Color(0xFF123B52),
    onPrimaryContainer = Color(0xFFCFF6FF),
    secondary = Color(0xFFB39DFF),
    onSecondary = Color(0xFF21005D),
    secondaryContainer = Color(0xFF2A2060),
    onSecondaryContainer = Color(0xFFE6DEFF),
    background = NexaNight,
    onBackground = Color(0xFFE8ECFF),
    surface = Color(0xFF111833),
    onSurface = Color(0xFFE8ECFF),
    surfaceVariant = Color(0xFF1B2347),
    onSurfaceVariant = Color(0xFFB8C0E0),
    outline = Color(0xFF4A5380),
    outlineVariant = Color(0xFF2A3260),
    error = Color(0xFFFF6B7A),
    errorContainer = Color(0xFF4A1B26),
    onErrorContainer = Color(0xFFFFD9DE)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0E7490),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF6FF),
    onPrimaryContainer = Color(0xFF00363D),
    secondary = Color(0xFF5B3FD6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6DEFF),
    onSecondaryContainer = Color(0xFF21005D),
    background = Color(0xFFF4F6FF),
    onBackground = Color(0xFF0B1020),
    surface = Color.White,
    onSurface = Color(0xFF0B1020),
    surfaceVariant = Color(0xFFE6EAFB),
    onSurfaceVariant = Color(0xFF454C6B),
    outline = Color(0xFF8089B0),
    outlineVariant = Color(0xFFD0D5EE),
    error = Color(0xFFBA1A2B),
    errorContainer = Color(0xFFFFDADF),
    onErrorContainer = Color(0xFF410009)
)

@Composable
fun NexaTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
}
