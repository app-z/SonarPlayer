package com.kmp.sonarplayer.presentation.feature.player

sealed interface PlayerEvent {
    data object TogglePlayPause : PlayerEvent
    data object Next : PlayerEvent
    data object Previous : PlayerEvent
    data class SeekToFraction(val fraction: Float) : PlayerEvent
    data object ToggleShuffle : PlayerEvent
    data object CycleRepeatMode : PlayerEvent
}

sealed interface PlayerEffect {
    data object OpenQueue : PlayerEffect
}
