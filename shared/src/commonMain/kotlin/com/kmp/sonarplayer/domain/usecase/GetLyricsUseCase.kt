package com.kmp.sonarplayer.domain.usecase

import com.kmp.sonarplayer.domain.model.LyricsItem
import com.kmp.sonarplayer.domain.repository.LyricsRepository

class GetLyricsUseCase(private val repository: LyricsRepository) {
    suspend operator fun invoke(trackId: String): Result<LyricsItem> = repository.getLyrics(trackId)
}
