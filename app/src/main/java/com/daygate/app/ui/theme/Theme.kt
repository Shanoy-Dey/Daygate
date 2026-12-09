package com.daygate.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val GateBlue = Color(0xFF3186FF)
val GateBlueDark = Color(0xFF9DD2FF)
val ClearedGreen = Color(0xFF22C55E)
val SnoozeAmber = Color(0xFFF59E0B)
val MissedCoral = Color(0xFFEF4444)

private val LightColors = lightColorScheme(
    primary = GateBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCF1FF),
    onPrimaryContainer = Color(0xFF0A2540),
    background = Color(0xFFF7F8FA),
    surface = Color.White,
    surfaceVariant = Color(0xFFEEF1F5)
)

private val DarkColors = darkColorScheme(
    primary = GateBlueDark,
    onPrimary = Color(0xFF062040),
    primaryContainer = Color(0xFF192967),
    onPrimaryContainer = Color(0xFFDCEBFF),
    background = Color(0xFF111318),
    surface = Color(0xFF1A1D24),
    surfaceVariant = Color(0xFF252932)
)

@Composable
fun DayGateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
