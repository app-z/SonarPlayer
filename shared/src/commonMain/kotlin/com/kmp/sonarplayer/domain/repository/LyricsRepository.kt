package com.kmp.sonarplayer.domain.repository

import com.kmp.sonarplayer.domain.model.SongWithArtist
import com.kmp.sonarplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow

/**
 * Song + author info source backed by a local database.
 *
 * Cache-first contract:
 *  1. observe the database; emits whenever the stored song/artist changes ([observeSongAndArtist]);
 *  2. on a cache miss, [ensureSongAndArtist] fetches from the internet and writes to the database;
 *  3. database triggers re-emission -> UI updates. Callers never push data to the UI manually.
 */
interface LyricsRepository {
    /**
     * Reactive song + artist info from the local database for [track].
     * Emits `null` while nothing is cached; re-emits on every database change.
     */
    fun observeSongAndArtist(track: Track): Flow<SongWithArtist?>

    /**
     * On entering the screen: check the database; if there is NO record (song/artist
     * info is missing), ask the service and cache it. No-op when already cached.
     *
     * On a cache miss the service is queried **by tag from the mp3/audio file**
     * (title/artist/album read from [Track.uri]); if there is no tag, **by file name**
     * ([Track.title]/the file's display name). [track] is passed through unchanged so
     * a concrete implementation can read real audio tags and resolve the file name.
     *
     * With [forceRefresh] the service is re-requested even when already cached,
     * and `musicmeta`'s own cache is bypassed; the fresh result overwrites the DB.
     */
    suspend fun ensureSongAndArtist(track: Track, forceRefresh: Boolean = false): Result<Unit>
}

/** No song source is connected for this track yet. */
class LyricsNotAvailableException(message: String) : Exception(message)
