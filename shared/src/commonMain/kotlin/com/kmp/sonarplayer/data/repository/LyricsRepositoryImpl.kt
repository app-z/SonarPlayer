package com.kmp.sonarplayer.data.repository

import com.kmp.sonarplayer.domain.model.LyricsItem
import com.kmp.sonarplayer.domain.repository.LyricsNotAvailableException
import com.kmp.sonarplayer.domain.repository.LyricsRepository

/**
 * Offline implementation.
 *
 * No lyrics source is wired in yet (the app plays local device audio and there is
 * no embedded `.lrc`/`.txt` reader or remote lyrics API). Until a real source is
 * plugged in, every request honestly reports that no lyrics are available.
 * Wire a real implementation here (e.g. read a `.lrc` file next to the track or
 * call a remote lyrics API) without touching domain or presentation.
 */
class LyricsRepositoryImpl : LyricsRepository {

    override suspend fun getLyrics(trackId: String): Result<LyricsItem> =
        Result.failure(
            LyricsNotAvailableException("No lyrics source is connected for track '$trackId'")
        )
}
