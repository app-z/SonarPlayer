package com.kmp.sonarplayer.domain.model

/** A user facing collection of tracks. */
data class Playlist(
    val id: String,
    val title: String,
    val subtitle: String,
    val tracks: List<Track>,
)
