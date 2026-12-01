package com.kmp.sonarplayer.di

import com.kmp.sonarplayer.presentation.feature.playlist.PlaylistViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val playlistModule = module {
    viewModelOf(::PlaylistViewModel)
}
