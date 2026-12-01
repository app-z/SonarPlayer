package com.kmp.sonarplayer.presentation.feature.lyrics

import com.kmp.sonarplayer.domain.model.LyricsItem

data class LyricsUiState(
    val isLoading: Boolean = false,
    val data: LyricsItem? = null,
    val error: String? = null,
)

sealed interface LyricsEvent {
    /** Load lyrics for the given track. */
    data class LoadLyrics(val trackId: String) : LyricsEvent

    /** Retry the last load after an error. */
    data object Retry : LyricsEvent

    /** Back button clicked. */
    data object OnBackClick : LyricsEvent
}

sealed interface LyricsEffect {
    /** One-shot: close the lyrics screen. */
    data object NavigateBack : LyricsEffect
}
