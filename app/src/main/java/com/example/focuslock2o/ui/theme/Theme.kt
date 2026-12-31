package com.example.focuslock2o.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = IndigoSoft,
    onPrimary = IndigoDeep,
    primaryContainer = Color(0xFF332A78),
    onPrimaryContainer = Color(0xFFE6E2FF),
    secondaryContainer = Color(0xFF332A78),
    onSecondaryContainer = Color(0xFFE6E2FF),
    background = Color(0xFF0F0D1C),
    onBackground = Color(0xFFEAE8F4),
    surface = Color(0xFF0F0D1C),
    onSurface = Color(0xFFEAE8F4),
    onSurfaceVariant = Color(0xFFABA7C0),
    surfaceVariant = Color(0xFF2A2742),
    surfaceContainerLow = Color(0xFF1A1730),
    surfaceContainer = Color(0xFF1A1730),
    surfaceContainerHigh = Color(0xFF232040),
    surfaceContainerHighest = Color(0xFF2A2742),
    outline = Color(0xFF6E6A88),
    outlineVariant = Color(0xFF34314D),
    error = Color(0xFFFF9C9C),
    errorContainer = Color(0xFF4A1F2C),
    onErrorContainer = Color(0xFFFFD9DC)
)

private val LightColorScheme = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E2FF),
    onPrimaryContainer = IndigoDeep,
    secondaryContainer = Color(0xFFE6E2FF),
    onSecondaryContainer = IndigoDeep,
    background = Color(0xFFF6F5FC),
    onBackground = Color(0xFF1A1830),
    surface = Color(0xFFF6F5FC),
    onSurface = Color(0xFF1A1830),
    onSurfaceVariant = Color(0xFF615D7A),
    surfaceVariant = Color(0xFFE9E7F5),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEDEBF7),
    outline = Color(0xFF8A86A3),
    outlineVariant = Color(0xFFDDDAEC),
    error = Color(0xFFC0303C),
    errorContainer = Color(0xFFFFE3E5),
    onErrorContainer = Color(0xFF5C0D16)
)

@Composable
fun FocusLock2OTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
