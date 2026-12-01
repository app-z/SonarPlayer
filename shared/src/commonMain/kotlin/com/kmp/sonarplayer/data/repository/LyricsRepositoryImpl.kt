package com.kmp.sonarplayer.data.repository

import com.kmp.sonarplayer.domain.model.SongWithArtist
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.domain.repository.LyricsNotAvailableException
import com.kmp.sonarplayer.domain.repository.LyricsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Fallback implementation used on platforms without a local database.
 *
 * No persistent database and no internet source are wired in here, so nothing is
 * ever cached and [observeSongAndArtist] always emits `null`. On Android this is
 * replaced by a Room-backed implementation (see `androidApp` `RoomLyricsRepository`).
 */
class LyricsRepositoryImpl : LyricsRepository {

    override fun observeSongAndArtist(track: Track): Flow<SongWithArtist?> = flowOf(null)

    override suspend fun ensureSongAndArtist(track: Track, forceRefresh: Boolean): Result<Unit> =
        Result.failure(LyricsNotAvailableException("No song source is connected for track '${track.id}'"))
}
