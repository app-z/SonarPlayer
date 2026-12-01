package com.kmp.sonarplayer.presentation.feature.playlist

import com.kmp.sonarplayer.domain.model.Playlist
import com.kmp.sonarplayer.domain.model.Track

data class PlaylistUiState(
    val isLoading: Boolean = false,
    val playlist: Playlist? = null,
    val error: String? = null,
) {
    val tracks: List<Track> get() = playlist?.tracks.orEmpty()
}

sealed interface PlaylistEvent {
    data class PlayAll(val shuffle: Boolean = false) : PlaylistEvent
    data class PlayTrack(val track: Track) : PlaylistEvent
}

sealed interface PlaylistEffect {
    data object OpenPlayer : PlaylistEffect
}
