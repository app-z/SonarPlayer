package com.kmp.sonarplayer.player

/** Thin platform wrapper around the OS audio engine. */
expect class PlatformAudioPlayer() {
    fun setSource(
        uri: String,
        onPrepared: () -> Unit,
        onCompletion: () -> Unit,
        onError: (String) -> Unit,
    )

    fun start()
    fun pause()
    fun stop()
    fun seekTo(positionMs: Long)
    fun release()

    val currentPositionMs: Long
    val durationMs: Long
    val isPlaying: Boolean
}
