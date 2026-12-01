package com.kmp.sonarplayer.domain.usecase

import com.kmp.sonarplayer.domain.repository.MusicRepository

class RefreshLibraryUseCase(private val repository: MusicRepository) {
    suspend operator fun invoke(): Result<Unit> = repository.refresh()
}
