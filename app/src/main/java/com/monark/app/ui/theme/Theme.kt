package com.monark.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Paleta inspirada en el logotipo MONARK (Platino/Champagne, Rubí Borgoña y Azul Noche)
val MonarkNavy = Color(0xFF1A2238)
val MonarkNavyDark = Color(0xFF101524)
val MonarkNavyLight = Color(0xFFECEEF3)
val MonarkRuby = Color(0xFF6E1423)
val MonarkGold = Color(0xFFC5A880)
val MonarkPlatinum = Color(0xFFE8E2D9)
val MonarkAccent = Color(0xFF8B1E32)
val MonarkSuccess = Color(0xFF2E7D32)
val MonarkWarning = Color(0xFFEF6C00)
val MonarkError = Color(0xFFC62828)
val MonarkSurface = Color(0xFFF8F7F5)

private val MonarkLightColors = lightColorScheme(
    primary = MonarkNavy,
    onPrimary = Color.White,
    primaryContainer = MonarkNavyLight,
    onPrimaryContainer = MonarkNavyDark,
    secondary = MonarkRuby,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF5E6E8),
    onSecondaryContainer = Color(0xFF4A0A15),
    tertiary = MonarkGold,
    background = MonarkSurface,
    surface = Color.White,
    onSurface = MonarkNavyDark,
    surfaceVariant = Color(0xFFF1EFEA),
    onSurfaceVariant = Color(0xFF5A5D68),
    error = MonarkError
)

private val MonarkDarkColors = darkColorScheme(
    primary = MonarkGold,
    onPrimary = MonarkNavyDark,
    primaryContainer = MonarkNavy,
    onPrimaryContainer = MonarkPlatinum,
    secondary = MonarkGold,
    onSecondary = MonarkNavyDark,
    secondaryContainer = Color(0xFF38121B),
    onSecondaryContainer = Color(0xFFF5E6E8),
    tertiary = MonarkGold,
    background = Color(0xFF101420),
    surface = Color(0xFF181F30),
    onSurface = Color(0xFFE8EAF2),
    surfaceVariant = Color(0xFF222B40),
    onSurfaceVariant = Color(0xFFC0C5D2),
    error = MonarkError
)

@Composable
fun MonarkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MonarkDarkColors else MonarkLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
