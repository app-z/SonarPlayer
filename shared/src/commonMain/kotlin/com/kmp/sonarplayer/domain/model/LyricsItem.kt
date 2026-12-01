package com.kmp.sonarplayer.domain.model

/** Song text (lyrics) for a track. */
data class LyricsItem(
    val trackId: String,
    val trackTitle: String,
    val artistName: String,
    /** Full song text. A blank line separates verses. */
    val text: String,
)
