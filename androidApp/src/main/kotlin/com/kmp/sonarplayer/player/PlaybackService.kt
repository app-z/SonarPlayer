package com.kmp.sonarplayer.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Looper
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.kmp.sonarplayer.MainActivity
import com.kmp.sonarplayer.domain.model.PlaybackState
import com.kmp.sonarplayer.domain.model.RepeatMode
import com.kmp.sonarplayer.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

/** Android-only Media3 foreground media session service. */
class PlaybackService : MediaSessionService() {

    private lateinit var musicPlayer: MusicPlayerController
    private lateinit var player: MusicPlayerControllerPlayer
    private lateinit var mediaSession: MediaSession

    override fun onCreate() {
        super.onCreate()
        AndroidAudioContext.appContext = applicationContext

        musicPlayer = GlobalContext.get().get<MusicPlayerController>()
        player = MusicPlayerControllerPlayer(Looper.getMainLooper(), musicPlayer)
        player.observe(lifecycleScope)

        mediaSession = MediaSession.Builder(this, player)
            .setId("sonar-player")
            .setSessionActivity(openAppPendingIntent())
            .build()
        addSession(mediaSession)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = mediaSession

    override fun onDestroy() {
        if (::mediaSession.isInitialized) {
            removeSession(mediaSession)
            mediaSession.release()
        }
        if (::player.isInitialized) {
            player.release()
        }
        super.onDestroy()
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getActivity(this, 0, intent, flags)
    }

    /**
     * Minimal Media3 [Player] adapter over the shared [MusicPlayerController].
     * It does not own another audio engine and does not release the shared controller.
     */
    private class MusicPlayerControllerPlayer(
        looper: Looper,
        private val musicPlayer: MusicPlayerController,
    ) : SimpleBasePlayer(looper) {

        private var observingScope: CoroutineScope? = null

        fun observe(scope: CoroutineScope) {
            observingScope = scope
            scope.launch {
                musicPlayer.state.collect {
                    invalidateState()
                }
            }
        }

        override fun getState(): State {
            val playback = musicPlayer.state.value
            val hasTrack = playback.currentTrack != null

            return State.Builder()
                .setAvailableCommands(availableCommands())
                .setPlayWhenReady(playback.isPlaying, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackState(playbackState(playback))
                .setIsLoading(hasTrack && !playback.isPrepared)
                .setPlayerError(null)
                .setRepeatMode(playback.repeatMode.toMedia3RepeatMode())
                .setShuffleModeEnabled(playback.shuffle)
                .setAudioAttributes(AudioAttributes.DEFAULT)
                .setVolume(1f)
                .setPlaylist(playback.queue.map(::toMediaItemData))
                .setCurrentMediaItemIndex(if (playback.queueIndex in playback.queue.indices) playback.queueIndex else C.INDEX_UNSET)
                .setContentPositionMs(playback.positionMs.coerceAtLeast(0L))
                .setMaxSeekToPreviousPositionMs(3_000L)
                .setSeekBackIncrementMs(10_000L)
                .setSeekForwardIncrementMs(10_000L)
                .build()
        }

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            if (playWhenReady) musicPlayer.resume() else musicPlayer.pause()
            return Futures.immediateVoidFuture()
        }

        override fun handlePrepare(): ListenableFuture<*> {
            musicPlayer.resume()
            return Futures.immediateVoidFuture()
        }

        override fun handleStop(): ListenableFuture<*> {
            musicPlayer.stop()
            return Futures.immediateVoidFuture()
        }

        override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

        override fun handleSetRepeatMode(repeatMode: Int): ListenableFuture<*> {
            musicPlayer.setRepeatMode(repeatMode.toDomainRepeatMode())
            return Futures.immediateVoidFuture()
        }

        override fun handleSetShuffleModeEnabled(shuffleModeEnabled: Boolean): ListenableFuture<*> {
            musicPlayer.setShuffle(shuffleModeEnabled)
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
            when (seekCommand) {
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS -> musicPlayer.previous()

                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT -> musicPlayer.next()

                Player.COMMAND_SEEK_TO_MEDIA_ITEM -> {
                    if (
                        mediaItemIndex != C.INDEX_UNSET &&
                        mediaItemIndex != musicPlayer.state.value.queueIndex
                    ) {
                        musicPlayer.moveTo(mediaItemIndex, autoPlay = true)
                    }
                    if (positionMs != C.TIME_UNSET) musicPlayer.seekTo(positionMs)
                }

                else -> if (positionMs != C.TIME_UNSET) musicPlayer.seekTo(positionMs)
            }
            return Futures.immediateVoidFuture()
        }

        private fun availableCommands(): Player.Commands =
            Player.Commands.Builder()
                .add(Player.COMMAND_PLAY_PAUSE)
                .add(Player.COMMAND_PREPARE)
                .add(Player.COMMAND_STOP)
                .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_MEDIA_ITEM)
                .add(Player.COMMAND_SET_REPEAT_MODE)
                .add(Player.COMMAND_SET_SHUFFLE_MODE)
                .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
                .add(Player.COMMAND_GET_TIMELINE)
                .add(Player.COMMAND_GET_METADATA)
                .build()

        private fun playbackState(playback: PlaybackState): Int = when {
            !playback.hasTrack -> Player.STATE_IDLE
            !playback.isPrepared -> Player.STATE_BUFFERING
            else -> Player.STATE_READY
        }

        private fun toMediaItemData(track: Track): SimpleBasePlayer.MediaItemData {
            val mediaItem = MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(track.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .setIsPlayable(true)
                        .build()
                )
                .build()

            return SimpleBasePlayer.MediaItemData.Builder(track.id)
                .setMediaItem(mediaItem)
                .setDurationUs(if (track.durationMs > 0L) track.durationMs * 1_000L else C.TIME_UNSET)
                .setIsSeekable(true)
                .build()
        }

        private fun RepeatMode.toMedia3RepeatMode(): Int = when (this) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }

        private fun Int.toDomainRepeatMode(): RepeatMode = when (this) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }
    }
}
