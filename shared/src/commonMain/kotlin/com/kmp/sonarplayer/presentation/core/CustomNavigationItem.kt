package com.kmp.sonarplayer.presentation.core

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

// Размеры капсулы
private val PillHeight = 32.dp
private val PillWidthSelected = 56.dp
private val IconBoxWidth = 48.dp

@Composable
fun RowScope.CustomNavigationItem(
    item: NavItem,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    // Анимация размера капсулы (плавно "вырастает")
    val pillWidth by animateDpAsState(
        targetValue = if (isSelected) PillWidthSelected else 0.dp,
        animationSpec = tween(300),
        label = "pillWidth",
    )

    // Анимация цвета иконки
    val iconColor by animateColorAsState(
        targetValue = if (isSelected) Color.White else InactiveIconColor.copy(alpha = 0.6f),
        animationSpec = tween(300),
        label = "iconColor",
    )

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null, // без серого ripple
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(pillWidth.coerceAtLeast(IconBoxWidth))
                .height(PillHeight)
                .clip(CircleShape)
                .background(if (isSelected) ActivePillColor else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = iconColor,
            )
        }
    }
}
