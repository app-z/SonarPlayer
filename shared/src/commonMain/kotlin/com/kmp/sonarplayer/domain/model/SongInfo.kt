package com.kmp.sonarplayer.domain.model

/**
 * Information about a song/track, sourced from the local database (cache-first)
 * and enriched from the internet on a cache miss, then persisted.
 *
 * `id` is the stable key the record is cached under (the track id on device).
 */
data class SongInfo(
    val id: String,
    val title: String,
    val artistName: String?,
    val album: String?,
    val durationMs: Long? = null,
    val genres: List<String> = emptyList(),
    /** Plain (non-synced) lyrics, if known. */
    val lyricsPlain: String? = null,
    /** Synced lyrics in LRC format, if known. */
    val lyricsSynced: String? = null,
    val lyricsInstrumental: Boolean? = null,
    val musicBrainzId: String? = null,
    val isrc: String? = null,
    val wikidataId: String? = null,
    /** epoch millis when this record was cached. */
    val fetchedAtMs: Long? = null,
)
