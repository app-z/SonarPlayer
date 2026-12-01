package com.kmp.sonarplayer.musicmeta

import com.kmp.sonarplayer.data.musicmeta.MusicMetaEnricher
import com.kmp.sonarplayer.domain.repository.LyricsRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Android-only wiring for the Room-backed [LyricsRepository].
 *
 * `contact` (URL/email) is folded into the MusicBrainz/Wikimedia User-Agent; the app
 * package name is used since no dedicated contact is configured.
 */
val androidMusicMetaModule = module {
    single { MusicMetaDatabase.create(androidContext()) }
    single { MusicMetaEnricher.create(contact = androidContext().packageName) }
    single<LyricsRepository> { RoomLyricsRepository(androidContext(), get(), get()) }
}
