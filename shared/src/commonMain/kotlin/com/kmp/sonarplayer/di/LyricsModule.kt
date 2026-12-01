package com.kmp.sonarplayer.di

import com.kmp.sonarplayer.domain.usecase.GetLyricsUseCase
import com.kmp.sonarplayer.presentation.feature.lyrics.LyricsViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * `LyricsRepository` is bound per platform:
 *  - Android: Room-backed `RoomLyricsRepository` (see `androidApp`),
 *  - iOS: shared no-database fallback `LyricsRepositoryImpl`.
 */
val lyricsModule = module {
    factoryOf(::GetLyricsUseCase)
    viewModelOf(::LyricsViewModel)
}
