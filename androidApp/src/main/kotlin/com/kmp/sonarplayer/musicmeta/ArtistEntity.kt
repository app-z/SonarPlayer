package com.kmp.sonarplayer.musicmeta

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cached record about an author/artist, obtained from the `musicmeta` Kotlin library
 * (MusicBrainz + Wikipedia + ...; `ARTIST_BIO`). Android-only Room cache.
 */
@Entity(tableName = "artists")
data class ArtistEntity(
    /** Normalized artist name (primary key). */
    @PrimaryKey val name: String,
    /** Artist biography (ARTIST_BIO), if found. */
    val bio: String?,
    /** Source of bio, e.g. "wikipedia" / "lastfm". */
    val bioSource: String?,
    /** Comma-joined genre names. */
    val genres: String?,
    /** ISO 3166-1 alpha-2 country, if known. */
    val country: String?,
    val photoUrl: String?,
    val musicBrainzId: String?,
    val wikidataId: String?,
    /** "name (role); name (role); ..." band members, if known. */
    val members: String?,
    val canonicalStatus: String?,
    /** epoch millis when this record was written. */
    val fetchedAtMs: Long,
)
