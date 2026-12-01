package com.kmp.sonarplayer.presentation.core

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.NavigationBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview

@Composable
fun FloatingBottomNavigation(
    modifier: Modifier = Modifier,
    selectedItem: NavItem = NavItem.Home,
    onItemSelected: (NavItem) -> Unit = {},
) {
    Box(
        modifier = modifier
            .background(Color.Transparent)
            .fillMaxWidth()
            .padding(horizontal = 64.dp, vertical = 16.dp) // Отступы от краев экрана
            .navigationBarsPadding(), // Отступ под системные кнопки навигации
    ) {
        // Без серого Material-ripple поверх пилюли при нажатии
        CompositionLocalProvider(LocalRippleConfiguration provides null) {
        NavigationBar(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp) // фиксированная высота, бар не раздувается
                .clip(RoundedCornerShape(50))
                .background(NavigationBarBg)
                .border(
                    width = 1.dp,
                    color = NavigationBarBorder,
                    shape = RoundedCornerShape(50),
                ),
            containerColor = Color.Transparent, // Прозрачный, так как фон задан в modifier
            tonalElevation = 0.dp, // Убираем стандартную тень Material
            windowInsets = WindowInsets(0.dp), // инсеты уже обрабатывает Scaffold
        ) {
            NavItem.entries.forEach { item ->
                CustomNavigationItem(
                    item = item,
                    isSelected = selectedItem == item,
                    onClick = { onItemSelected(item) },
                )
            }
        }
        }
    }
}

@Preview
@Composable
private fun FloatingBottomNavigationPreview() {
    SonarPlayerTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            FloatingBottomNavigation(
                modifier = Modifier.align(Alignment.BottomCenter),
                selectedItem = NavItem.Home,
            )
        }
    }
}

