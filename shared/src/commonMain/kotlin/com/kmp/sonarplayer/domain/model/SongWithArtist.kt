package com.kmp.sonarplayer.domain.model

/** Song info together with its cached author/artist info (if known). */
data class SongWithArtist(
    val song: SongInfo,
    val artist: ArtistInfo?,
)
