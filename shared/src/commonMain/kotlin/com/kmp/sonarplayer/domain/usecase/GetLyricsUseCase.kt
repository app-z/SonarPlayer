package com.kmp.sonarplayer.domain.usecase

import com.kmp.sonarplayer.domain.model.SongWithArtist
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.domain.repository.LyricsRepository
import kotlinx.coroutines.flow.Flow

/**
 * Song + artist info for a track.
 *
 * Reactive: [observe] streams from the database; [ensureLoaded] triggers a
 * database-first check with internet fallback + caching.
 */
class GetLyricsUseCase(private val repository: LyricsRepository) {
    /** Reactive song + artist info from the database. */
    fun observe(track: Track): Flow<SongWithArtist?> = repository.observeSongAndArtist(track)

    /**
     * Ensure the database has song + artist info; fetch from internet + cache if missing.
     * With [forceRefresh] re-request from the service even when already cached.
     */
    suspend fun ensureLoaded(track: Track, forceRefresh: Boolean = false): Result<Unit> =
        repository.ensureSongAndArtist(track, forceRefresh)
}
