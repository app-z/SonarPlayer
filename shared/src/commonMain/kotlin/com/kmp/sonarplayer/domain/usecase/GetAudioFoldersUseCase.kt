package com.kmp.sonarplayer.domain.usecase

import com.kmp.sonarplayer.domain.model.AudioFolder
import com.kmp.sonarplayer.domain.repository.MusicRepository
import kotlinx.coroutines.flow.Flow

class GetAudioFoldersUseCase(private val repository: MusicRepository) {
    operator fun invoke(): Flow<List<AudioFolder>> = repository.observeFolders()
}
