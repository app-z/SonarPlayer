package com.kmp.sonarplayer.presentation.feature.library

import com.kmp.sonarplayer.domain.model.AudioFolder
import com.kmp.sonarplayer.domain.model.Track

data class LibraryUiState(
    val isLoading: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val folders: List<AudioFolder> = emptyList(),
    val query: String = "",
    val error: String? = null,
) {
    val filteredTracks: List<Track>
        get() = if (query.isBlank()) tracks else tracks.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.folder.contains(query, ignoreCase = true)
        }
}

sealed interface LibraryEvent {
    data object Refresh : LibraryEvent
    data class SetQuery(val query: String) : LibraryEvent
    data class PlayTrack(val track: Track) : LibraryEvent
    data class PlayFolder(val folder: AudioFolder) : LibraryEvent
}

sealed interface LibraryEffect {
    data object OpenPlayer : LibraryEffect
}
