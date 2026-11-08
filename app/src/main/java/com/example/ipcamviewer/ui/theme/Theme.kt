package com.example.ipcamviewer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode {
    SYSTEM,
    DARK,
    TERMINAL
}

val LocalAppThemeMode = staticCompositionLocalOf { AppThemeMode.DARK }

// Default Material dark
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF90CAF9),
    onPrimary = Color(0xFF0D1B2A),
    secondary = Color(0xFF80CBC4),
    tertiary = Color(0xFFCE93D8),
    background = Color(0xFF121212),
    surface = Color(0xFF1E1E1E),
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0),
    error = Color(0xFFCF6679)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1976D2),
    secondary = Color(0xFF00796B),
    tertiary = Color(0xFF7B1FA2),
    background = Color(0xFFF5F5F5),
    surface = Color.White
)

// Terminal / IMG//BASE64 style: near-black + neon green
private val TerminalColorScheme = darkColorScheme(
    primary = Color(0xFF2DFF7A),
    onPrimary = Color(0xFF02140A),
    secondary = Color(0xFF1FBF5B),
    tertiary = Color(0xFFF2B04A),
    background = Color(0xFF050806),
    surface = Color(0xFF0A0F0C),
    surfaceVariant = Color(0xFF16241B),
    onBackground = Color(0xFFC9D8CF),
    onSurface = Color(0xFFC9D8CF),
    onSurfaceVariant = Color(0xFF6F8577),
    outline = Color(0xFF1F3828),
    error = Color(0xFFFF5C5C),
    onError = Color(0xFF1A0505)
)

@Composable
fun IpCamViewerTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.SYSTEM ->
            if (isSystemInDarkTheme()) DarkColorScheme else LightColorScheme
        AppThemeMode.DARK -> DarkColorScheme
        AppThemeMode.TERMINAL -> TerminalColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
