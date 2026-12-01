package com.kmp.sonarplayer.di

import org.koin.dsl.module

val appModule = module {
    includes(
        musicModule,
        homeModule,
        libraryModule,
        playlistModule,
        playerModule,
        lyricsModule,
    )
}
