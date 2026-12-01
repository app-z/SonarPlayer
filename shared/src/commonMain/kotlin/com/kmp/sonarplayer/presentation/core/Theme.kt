package com.kmp.sonarplayer.presentation.core

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Palette extracted from the "Music Player App UI Template (Community)" Figma file.
val SonarBackground = Color(0xFF0E0E10)
val SonarSurface = Color(0xFF1A1226)
val SonarSurfaceVariant = Color(0xFF241A33)
val SonarOnSurface = Color(0xFFFFFFFF)
val SonarOnSurfaceVariant = Color(0xFFA1A1AA) // A1A1AA in template
val SonarPrimary = Color(0xFF8A5CF6)        // purple (gradient start)
val SonarSecondary = Color(0xFF3B82F6)      // blue (gradient end)
val SonarAccentBlue = Color(0xFF628DCE)     // #628DCE in template

private val DarkColors = darkColorScheme(
    primary = SonarPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A2E7A),
    onPrimaryContainer = Color(0xFFE7E0FF),
    secondary = SonarSecondary,
    onSecondary = Color.White,
    background = SonarBackground,
    onBackground = SonarOnSurface,
    surface = SonarSurface,
    onSurface = SonarOnSurface,
    surfaceVariant = SonarSurfaceVariant,
    onSurfaceVariant = SonarOnSurfaceVariant,
)

private val LightColors = lightColorScheme(
    primary = SonarPrimary,
    secondary = SonarSecondary,
)

@Composable
fun SonarPlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
