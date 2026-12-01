package com.kmp.sonarplayer.di

import com.kmp.sonarplayer.presentation.feature.library.LibraryViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val libraryModule = module {
    viewModelOf(::LibraryViewModel)
}
