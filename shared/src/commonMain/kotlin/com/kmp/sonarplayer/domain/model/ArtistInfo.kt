package com.kmp.sonarplayer.domain.model

/**
 * Information about an author/artist, sourced from the local database (cache-first)
 * and enriched from the internet on a cache miss, then persisted.
 *
 * `name` is the normalized primary key (lowercase, whitespace-collapsed).
 */
data class ArtistInfo(
    val name: String,
    /** Artist biography, if found. */
    val bio: String? = null,
    /** Source of bio, e.g. "wikipedia" / "lastfm". */
    val bioSource: String? = null,
    val genres: List<String> = emptyList(),
    /** ISO 3166-1 alpha-2 country, if known. */
    val country: String? = null,
    val photoUrl: String? = null,
    val musicBrainzId: String? = null,
    val wikidataId: String? = null,
    /** Band members, if known ("name (role)"). */
    val members: List<String> = emptyList(),
    /** Canonical-status name from the source, e.g. "RESOLVED" / "AMBIGUOUS". */
    val canonicalStatus: String? = null,
    /** epoch millis when this record was cached. */
    val fetchedAtMs: Long? = null,
)
