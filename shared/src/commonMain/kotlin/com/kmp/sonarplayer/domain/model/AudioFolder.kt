package com.kmp.sonarplayer.domain.model

/** A folder on the device that contains audio files. */
data class AudioFolder(
    val name: String,
    val path: String,
    val trackCount: Int,
)
