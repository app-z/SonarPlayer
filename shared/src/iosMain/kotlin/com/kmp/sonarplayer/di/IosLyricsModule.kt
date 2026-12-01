package com.kmp.sonarplayer.di

import com.kmp.sonarplayer.data.repository.LyricsRepositoryImpl
import com.kmp.sonarplayer.domain.repository.LyricsRepository
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** iOS has no local database/internet source wired in; use the no-database fallback. */
val iosLyricsModule = module {
    singleOf(::LyricsRepositoryImpl) bind LyricsRepository::class
}
