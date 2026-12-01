package com.kmp.sonarplayer.presentation.feature.playlist

import androidx.lifecycle.ViewModel
import com.kmp.sonarplayer.domain.model.Playlist
import com.kmp.sonarplayer.player.MusicPlayerController
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

class PlaylistViewModel(
    private val musicPlayer: MusicPlayerController,
) : ViewModel() {

    private val _state = MutableStateFlow(PlaylistUiState())
    val state: StateFlow<PlaylistUiState> = _state.asStateFlow()

    private val _effects = Channel<PlaylistEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun setPlaylist(playlist: Playlist) {
        _state.update { it.copy(playlist = playlist) }
    }

    fun onEvent(event: PlaylistEvent) {
        val tracks = _state.value.tracks
        when (event) {
            is PlaylistEvent.PlayAll -> {
                if (tracks.isEmpty()) return
                if (event.shuffle) musicPlayer.toggleShuffle()
                musicPlayer.setQueue(tracks, startIndex = 0, autoPlay = true)
                _effects.trySend(PlaylistEffect.OpenPlayer)
            }

            is PlaylistEvent.PlayTrack -> {
                musicPlayer.playTrack(event.track, tracks)
                _effects.trySend(PlaylistEffect.OpenPlayer)
            }
        }
    }
}
