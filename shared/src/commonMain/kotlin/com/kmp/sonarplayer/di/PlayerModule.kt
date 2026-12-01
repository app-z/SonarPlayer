package com.kmp.sonarplayer.di

import com.kmp.sonarplayer.presentation.feature.player.PlayerViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val playerModule = module {
    viewModelOf(::PlayerViewModel)
}
