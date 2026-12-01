package com.kmp.sonarplayer.presentation.feature.lyrics

import com.kmp.sonarplayer.domain.model.ArtistInfo
import com.kmp.sonarplayer.domain.model.LyricsItem
import com.kmp.sonarplayer.domain.model.SongInfo

data class LyricsUiState(
    val isLoading: Boolean = false,
    val data: LyricsItem? = null,
    /** Full song info loaded from the database, if any. */
    val song: SongInfo? = null,
    /** Cached author/artist info loaded from the database, if any. */
    val artist: ArtistInfo? = null,
    val error: String? = null,
)

sealed interface LyricsEvent {
    /** Load lyrics for the given track. */
    data class LoadLyrics(val trackId: String) : LyricsEvent

    /** Retry the last load after an error. */
    data object Retry : LyricsEvent

    /** Force re-request song info from the service (bypass cache) and update. */
    data object Refresh : LyricsEvent

    /** Back button clicked. */
    data object OnBackClick : LyricsEvent
}

sealed interface LyricsEffect {
    /** One-shot: close the lyrics screen. */
    data object NavigateBack : LyricsEffect
}
