package com.kmp.sonarplayer.di

import com.kmp.sonarplayer.data.repository.LyricsRepositoryImpl
import com.kmp.sonarplayer.domain.repository.LyricsRepository
import com.kmp.sonarplayer.domain.usecase.GetLyricsUseCase
import com.kmp.sonarplayer.presentation.feature.lyrics.LyricsViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

val lyricsModule = module {
    singleOf(::LyricsRepositoryImpl) bind LyricsRepository::class
    factoryOf(::GetLyricsUseCase)
    viewModelOf(::LyricsViewModel)
}
