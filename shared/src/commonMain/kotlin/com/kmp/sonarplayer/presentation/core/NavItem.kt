package com.kmp.sonarplayer.presentation.core

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class NavItem(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    Library("Library", Icons.Filled.LibraryMusic),
}

// Цвета из дизайна
val ActivePillColor = Color(0xFF6D74FF) // Ярко-синий/фиолетовый
val InactiveIconColor = Color.White
val NavigationBarBg = Color(0xFF1E1E24).copy(alpha = 0.85f) // Тёмный полупрозрачный
val NavigationBarBorder = Color(0xFF33333D)
