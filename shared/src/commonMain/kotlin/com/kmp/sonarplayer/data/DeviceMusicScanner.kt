package com.kmp.sonarplayer.data

import com.kmp.sonarplayer.domain.model.Track

/** Discovers audio files across device storage (including `Download` and other folders). */
expect class DeviceMusicScanner() {
    suspend fun scanAudio(): List<Track>
}
