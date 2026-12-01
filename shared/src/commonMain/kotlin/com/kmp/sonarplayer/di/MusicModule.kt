package com.kmp.sonarplayer.di

import com.kmp.sonarplayer.data.DeviceMusicScanner
import com.kmp.sonarplayer.data.repository.MusicRepositoryImpl
import com.kmp.sonarplayer.domain.repository.MusicRepository
import com.kmp.sonarplayer.domain.usecase.GetAudioFoldersUseCase
import com.kmp.sonarplayer.domain.usecase.GetPlaylistsUseCase
import com.kmp.sonarplayer.domain.usecase.GetTracksUseCase
import com.kmp.sonarplayer.domain.usecase.RefreshLibraryUseCase
import com.kmp.sonarplayer.player.MusicPlayerController
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val musicModule = module {
    singleOf(::DeviceMusicScanner)
    singleOf(::MusicRepositoryImpl) bind MusicRepository::class
    singleOf(::MusicPlayerController)

    factoryOf(::GetTracksUseCase)
    factoryOf(::GetPlaylistsUseCase)
    factoryOf(::GetAudioFoldersUseCase)
    factoryOf(::RefreshLibraryUseCase)
}
