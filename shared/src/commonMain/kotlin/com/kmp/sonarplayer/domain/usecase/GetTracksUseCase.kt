package com.kmp.sonarplayer.domain.usecase

import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.domain.repository.MusicRepository
import kotlinx.coroutines.flow.Flow

class GetTracksUseCase(private val repository: MusicRepository) {
    operator fun invoke(): Flow<List<Track>> = repository.observeTracks()
}
