package com.kmp.sonarplayer.domain.usecase

import com.kmp.sonarplayer.domain.model.Playlist
import com.kmp.sonarplayer.domain.repository.MusicRepository
import kotlinx.coroutines.flow.Flow

class GetPlaylistsUseCase(private val repository: MusicRepository) {
    operator fun invoke(): Flow<List<Playlist>> = repository.observePlaylists()
}
