package com.kmp.sonarplayer.presentation.feature.home

import com.kmp.sonarplayer.domain.model.Playlist
import com.kmp.sonarplayer.domain.model.Track

data class HomeUiState(
    val isLoading: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val selectedChip: String = CHIP_ALL,
    val error: String? = null,
) {
    val filteredTracks: List<Track>
        get() = when (selectedChip) {
            CHIP_ALL -> tracks
            else -> tracks.filter { track ->
                val keyword = if (selectedChip == "Late Night") "night" else selectedChip.lowercase()
                track.title.lowercase().contains(keyword) ||
                    track.artist.lowercase().contains(keyword) ||
                    track.folder.lowercase().contains(keyword) ||
                    track.album.orEmpty().lowercase().contains(keyword)
            }
        }
}

const val CHIP_ALL = "All"
val HOME_CHIPS = listOf(CHIP_ALL, "Chill", "Workout", "Focus", "Late Night")

sealed interface HomeEvent {
    data object Refresh : HomeEvent
    data class SelectChip(val chip: String) : HomeEvent
    data class PlayTrack(val track: Track) : HomeEvent
    data class OpenPlaylist(val playlist: Playlist) : HomeEvent
}

sealed interface HomeEffect {
    data object OpenPlayer : HomeEffect
    data class OpenPlaylist(val playlist: Playlist) : HomeEffect
}
