package com.kmp.sonarplayer.player

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.darwin.NSObject
import platform.Foundation.NSURL

@OptIn(ExperimentalForeignApi::class)
actual class PlatformAudioPlayer actual constructor() {

    private var audioPlayer: AVAudioPlayer? = null
    private var delegate: PlayerDelegate? = null

    actual fun setSource(
        uri: String,
        onPrepared: () -> Unit,
        onCompletion: () -> Unit,
        onError: (String) -> Unit,
    ) {
        release()
        try {
            val url = when {
                uri.startsWith("file://") -> NSURL(string = uri)
                uri.contains("://") -> NSURL(string = uri)
                else -> NSURL.fileURLWithPath(uri)
            }

            val player = AVAudioPlayer(contentsOfURL = url, error = null)
            val del = PlayerDelegate(onCompletion)
            delegate = del
            player.delegate = del
            audioPlayer = player

            if (player.prepareToPlay()) {
                onPrepared()
            } else {
                onError("Failed to prepare audio")
            }
        } catch (t: Throwable) {
            onError(t.message ?: "Failed to open source")
            release()
        }
    }

    actual fun start() {
        audioPlayer?.play()
    }

    actual fun pause() {
        audioPlayer?.pause()
    }

    actual fun stop() {
        audioPlayer?.stop()
        audioPlayer?.currentTime = 0.0
    }

    actual fun seekTo(positionMs: Long) {
        audioPlayer?.currentTime = positionMs / 1000.0
    }

    actual fun release() {
        runCatching { audioPlayer?.stop() }
        audioPlayer?.delegate = null
        audioPlayer = null
        delegate = null
    }

    actual val currentPositionMs: Long
        get() = ((audioPlayer?.currentTime ?: 0.0) * 1000.0).toLong()

    actual val durationMs: Long
        get() = ((audioPlayer?.duration ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)

    actual val isPlaying: Boolean
        get() = audioPlayer?.playing ?: false
}

@OptIn(ExperimentalForeignApi::class)
private class PlayerDelegate(
    private val onCompletion: () -> Unit,
) : NSObject(), AVAudioPlayerDelegateProtocol {
    override fun audioPlayerDidFinishPlaying(player: AVAudioPlayer, successfully: Boolean) {
        onCompletion()
    }
}
