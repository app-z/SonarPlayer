package com.kmp.sonarplayer.player

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri

/** Holds the application context for platform components. */
object AndroidAudioContext {
    lateinit var appContext: Context
}

actual class PlatformAudioPlayer actual constructor() {

    private var mediaPlayer: MediaPlayer? = null

    actual fun setSource(
        uri: String,
        onPrepared: () -> Unit,
        onCompletion: () -> Unit,
        onError: (String) -> Unit,
    ) {
        release()
        val player = MediaPlayer()
        mediaPlayer = player
        try {
            val parsed = Uri.parse(uri)
            when (parsed.scheme) {
                "content", "android.resource", "http", "https", "file" ->
                    player.setDataSource(AndroidAudioContext.appContext, parsed)

                else -> player.setDataSource(uri)
            }
            player.setOnPreparedListener {
                it.seekTo(0)
                onPrepared()
            }
            player.setOnCompletionListener { onCompletion() }
            player.setOnErrorListener { _, what, extra ->
                onError("MediaPlayer error what=$what extra=$extra")
                true
            }
            player.prepareAsync()
        } catch (t: Throwable) {
            onError(t.message ?: "Failed to open source")
            release()
        }
    }

    actual fun start() {
        mediaPlayer?.start()
    }

    actual fun pause() {
        runCatching { if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause() }
    }

    actual fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.seekTo(0)
        }
    }

    actual fun seekTo(positionMs: Long) {
        runCatching { mediaPlayer?.seekTo(positionMs.toInt()) }
    }

    actual fun release() {
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    actual val currentPositionMs: Long
        get() = runCatching { mediaPlayer?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)

    actual val durationMs: Long
        get() = runCatching { mediaPlayer?.duration?.toLong()?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)

    actual val isPlaying: Boolean
        get() = runCatching { mediaPlayer?.isPlaying ?: false }.getOrDefault(false)
}
