package com.kmp.sonarplayer.presentation.feature.player

import androidx.lifecycle.ViewModel
import com.kmp.sonarplayer.domain.model.PlaybackState
import com.kmp.sonarplayer.player.MusicPlayerController
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow

class PlayerViewModel(
    private val musicPlayer: MusicPlayerController,
) : ViewModel() {

    val state: StateFlow<PlaybackState> = musicPlayer.state

    private val _effects = Channel<PlayerEffect>(Channel.BUFFERED)
    val effects: Flow<PlayerEffect> = _effects.receiveAsFlow()

    fun onEvent(event: PlayerEvent) {
        when (event) {
            PlayerEvent.TogglePlayPause -> musicPlayer.togglePlayPause()
            PlayerEvent.Next -> musicPlayer.next()
            PlayerEvent.Previous -> musicPlayer.previous()
            is PlayerEvent.SeekToFraction -> musicPlayer.seekToFraction(event.fraction)
            PlayerEvent.ToggleShuffle -> musicPlayer.toggleShuffle()
            PlayerEvent.CycleRepeatMode -> musicPlayer.cycleRepeatMode()
        }
    }
}
