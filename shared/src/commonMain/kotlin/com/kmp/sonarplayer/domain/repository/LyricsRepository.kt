package com.kmp.sonarplayer.domain.repository

import com.kmp.sonarplayer.domain.model.LyricsItem

/** Source of song lyrics. */
interface LyricsRepository {
    /** Returns lyrics for the given track. */
    suspend fun getLyrics(trackId: String): Result<LyricsItem>
}

/** No lyrics source is connected for this track yet. */
class LyricsNotAvailableException(message: String) : Exception(message)
