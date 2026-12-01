package com.kmp.sonarplayer.musicmeta

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cached record about a song, obtained from the `musicmeta` Kotlin library
 * (MusicBrainz + LRCLIB + ...). Android-only (Room in `androidApp`, nothing in commonMain/iOS).
 */
@Entity(tableName = "songs")
data class SongEntity(
    /** Cache key for the musicmeta request (mode + normalized title/artist/album). */
    @PrimaryKey val queryKey: String,
    /** Which request mode produced this record: BY_TAGS / BY_FILE_NAME. */
    val cacheSource: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val durationMs: Long?,
    /** Comma-joined genre names. */
    val genres: String?,
    /** Plain lyrics (LYRICS_PLAIN, e.g. LRCLIB). */
    val lyricsPlain: String?,
    /** Synced lyrics in LRC format (LYRICS_SYNCED, e.g. LRCLIB). */
    val lyricsSynced: String?,
    val lyricsInstrumental: Boolean?,
    val musicBrainzId: String?,
    val isrc: String?,
    val wikidataId: String?,
    /** musicmeta CanonicalStatus name (e.g. RESOLVED / AMBIGUOUS / UNRESOLVED ...). */
    val canonicalStatus: String?,
    /** Link to [ArtistEntity.name]; not a hard FK so partial data can still be cached. */
    val artistName: String?,
    /** epoch millis when this record was written. */
    val fetchedAtMs: Long,
)
