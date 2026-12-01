package com.kmp.sonarplayer.domain.model

/** A single playable audio file discovered on the device. */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    /** Platform specific location: `content://`/`file://` URI on Android, file path on iOS. */
    val uri: String,
    /** Folder / collection the track was found in (e.g. `Download`, `Music`). */
    val folder: String,
    val durationMs: Long = 0L,
    val album: String? = null,
)
