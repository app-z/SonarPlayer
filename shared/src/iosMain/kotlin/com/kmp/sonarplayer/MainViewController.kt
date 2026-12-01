package com.kmp.sonarplayer

import androidx.compose.ui.window.ComposeUIViewController
import com.kmp.sonarplayer.data.IosMusicFolders
import com.kmp.sonarplayer.di.appModule
import com.kmp.sonarplayer.di.iosLyricsModule
import com.kmp.sonarplayer.domain.repository.MusicRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.context.startKoin
import org.koin.mp.KoinPlatform
import platform.UIKit.UIViewController

private var koinStarted = false

fun MainViewController(): UIViewController {
    if (!koinStarted) {
        startKoin { modules(appModule, iosLyricsModule) }
        koinStarted = true
    }
    return ComposeUIViewController { App() }
}

/** Called from Swift when the user grants access to a folder via the document picker. */
fun addIosMusicFolder(path: String) {
    IosMusicFolders.addFolder(path)
    refreshIosMusicLibrary()
}

fun refreshIosMusicLibrary() {
    CoroutineScope(Dispatchers.Default).launch {
        runCatching { KoinPlatform.getKoin().get<MusicRepository>().refresh() }
    }
}
