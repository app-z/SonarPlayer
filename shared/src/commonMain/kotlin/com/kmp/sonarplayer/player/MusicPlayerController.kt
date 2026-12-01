package com.kmp.sonarplayer.player

import com.kmp.sonarplayer.domain.model.PlaybackState
import com.kmp.sonarplayer.domain.model.RepeatMode
import com.kmp.sonarplayer.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Application wide playback coordinator shared by all screens. */
class MusicPlayerController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val platform = PlatformAudioPlayer()

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var tickerJob: Job? = null

    // ---------- Queue control ----------

    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        val list = queue.ifEmpty { listOf(track) }
        val index = list.indexOfFirst { it.id == track.id && it.uri == track.uri }.let { if (it < 0) 0 else it }
        setQueue(list, index, autoPlay = true)
    }

    fun setQueue(queue: List<Track>, startIndex: Int, autoPlay: Boolean = true) {
        if (queue.isEmpty()) return
        val index = startIndex.coerceIn(0, queue.lastIndex)
        _state.update {
            it.copy(
                queue = queue,
                queueIndex = index,
                currentTrack = queue[index],
                positionMs = 0L,
                durationMs = queue[index].durationMs,
                isPrepared = false,
                error = null,
            )
        }
        loadCurrent(autoPlay)
    }

    private fun loadCurrent(autoPlay: Boolean) {
        val track = _state.value.currentTrack ?: return
        platform.setSource(
            uri = track.uri,
            onPrepared = {
                val duration = platform.durationMs.takeIf { it > 0 } ?: track.durationMs
                _state.update { it.copy(isPrepared = true, durationMs = duration, error = null) }
                if (autoPlay || _state.value.isPlaying) {
                    platform.start()
                    _state.update { it.copy(isPlaying = true) }
                    startTicker()
                }
            },
            onCompletion = { onTrackCompleted() },
            onError = { message ->
                _state.update { it.copy(isPlaying = false, error = message) }
            },
        )
    }

    private fun onTrackCompleted() {
        val s = _state.value
        when (s.repeatMode) {
            RepeatMode.ONE -> {
                platform.seekTo(0)
                platform.start()
                _state.update { it.copy(positionMs = 0L, isPlaying = true) }
            }

            RepeatMode.ALL -> {
                if (s.queue.isNotEmpty()) {
                    val nextIndex = (s.queueIndex + 1) % s.queue.size
                    moveTo(nextIndex, autoPlay = true)
                }
            }

            RepeatMode.OFF -> {
                if (s.queueIndex < s.queue.lastIndex) {
                    moveTo(s.queueIndex + 1, autoPlay = true)
                } else {
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                    platform.stop()
                    stopTicker()
                }
            }
        }
    }

    fun moveTo(index: Int, autoPlay: Boolean = true) {
        val s = _state.value
        if (s.queue.isEmpty()) return
        val target = index.coerceIn(0, s.queue.lastIndex)
        _state.update {
            it.copy(
                queueIndex = target,
                currentTrack = it.queue[target],
                positionMs = 0L,
                durationMs = it.queue[target].durationMs,
                isPrepared = false,
            )
        }
        loadCurrent(autoPlay)
    }

    // ---------- Transport ----------

    fun togglePlayPause() {
        if (_state.value.isPlaying) pause() else resume()
    }

    fun resume() {
        if (!_state.value.isPrepared) {
            loadCurrent(autoPlay = true)
            return
        }
        platform.start()
        _state.update { it.copy(isPlaying = true) }
        startTicker()
    }

    fun pause() {
        platform.pause()
        _state.update { it.copy(isPlaying = false) }
        stopTicker()
        syncPosition()
    }

    fun next() {
        val s = _state.value
        if (s.queue.isEmpty()) return
        val nextIndex = when {
            s.shuffle -> randomIndex(s.queueIndex, s.queue.size)
            s.queueIndex < s.queue.lastIndex -> s.queueIndex + 1
            s.repeatMode == RepeatMode.ALL -> 0
            else -> s.queueIndex
        }
        moveTo(nextIndex, autoPlay = true)
    }

    fun previous() {
        val s = _state.value
        if (s.queue.isEmpty()) return
        // Restart current track if we are past the first 3 seconds.
        if (s.positionMs > 3000L) {
            seekTo(0)
            return
        }
        val prevIndex = when {
            s.queueIndex > 0 -> s.queueIndex - 1
            s.repeatMode == RepeatMode.ALL -> s.queue.lastIndex
            else -> 0
        }
        moveTo(prevIndex, autoPlay = true)
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        platform.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekToFraction(fraction: Float) {
        seekTo((fraction.coerceIn(0f, 1f) * _state.value.durationMs).toLong())
    }

    fun toggleShuffle() = setShuffle(!_state.value.shuffle)

    fun setShuffle(shuffle: Boolean) = _state.update { it.copy(shuffle = shuffle) }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        setRepeatMode(next)
    }

    fun setRepeatMode(repeatMode: RepeatMode) = _state.update { it.copy(repeatMode = repeatMode) }

    fun stop() {
        platform.stop()
        stopTicker()
        _state.update { it.copy(isPlaying = false, positionMs = 0L) }
    }

    // ---------- Internals ----------

    private fun randomIndex(current: Int, size: Int): Int {
        if (size <= 1) return current
        var next = current
        while (next == current) next = kotlin.random.Random.nextInt(size)
        return next
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                syncPosition()
                delay(500)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun syncPosition() {
        val position = platform.currentPositionMs
        val duration = platform.durationMs.takeIf { it > 0 } ?: _state.value.durationMs
        _state.update { it.copy(positionMs = position, durationMs = duration) }
    }

    fun release() {
        stopTicker()
        platform.release()
        scope.cancel()
    }
}
