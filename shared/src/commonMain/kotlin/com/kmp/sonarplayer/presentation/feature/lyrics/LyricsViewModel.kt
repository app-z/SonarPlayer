package com.kmp.sonarplayer.presentation.feature.lyrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.sonarplayer.domain.model.LyricsItem
import com.kmp.sonarplayer.domain.model.SongWithArtist
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.domain.repository.MusicRepository
import com.kmp.sonarplayer.domain.usecase.GetLyricsUseCase
import com.kmp.sonarplayer.util.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LyricsViewModel(
    private val getLyrics: GetLyricsUseCase,
    private val musicRepository: MusicRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LyricsUiState())
    val state: StateFlow<LyricsUiState> = _state.asStateFlow()

    private val _effects = Channel<LyricsEffect>(Channel.BUFFERED)
    val effects: Flow<LyricsEffect> = _effects.receiveAsFlow()

    private var lastTrackId: String? = null
    private var loadJob: Job? = null

    fun onEvent(event: LyricsEvent) {
        when (event) {
            is LyricsEvent.LoadLyrics -> loadLyrics(event.trackId)
            LyricsEvent.Retry -> lastTrackId?.let { loadLyrics(it) }
            LyricsEvent.Refresh -> lastTrackId?.let { loadLyrics(it, forceRefresh = true) }
            LyricsEvent.OnBackClick -> _effects.trySend(LyricsEffect.NavigateBack)
        }
    }

    /**
     * On entering the screen:
     *  1. subscribe to the local database; the database triggers UI updates;
     *  2. check the database; if there is NO record, ask the service and cache
     *     the result (the cache write re-triggers the stream).
     *
     * The service is queried **by tag from the mp3** (title/artist/album read
     * from the audio file), or **by file name** when there is no tag. That
     * tag/file-name key construction happens in the [com.kmp.sonarplayer.domain.repository.LyricsRepository]
     * implementation behind [getLyrics]; the [Track] (incl. its `uri`, so real
     * audio tags can be read, and its `title`, so a file name fallback exists)
     * is handed down unchanged.
     */
    private fun loadLyrics(trackId: String, forceRefresh: Boolean = false) {
        lastTrackId = trackId
        loadJob?.cancel()
        _state.update { it.copy(isLoading = true, error = null) }

        loadJob = viewModelScope.launch {
            try {
                AppLog.d(TAG, "loadLyrics in: trackId='$trackId' forceRefresh=$forceRefresh")
                val track = resolveTrack(trackId)
                AppLog.d(TAG, "resolved track: id='${track.id}' title='${track.title}' artist='${track.artist}' uri='${track.uri}'")

                // Database -> UI (reactive). UI is not driven by manual updates after fetching.
                // This child stays active until [loadJob] is cancelled; a re-trigger cancels it.
                // Errors from the database stream must not leave `isLoading` stuck.
                launch {
                    getLyrics.observe(track)
                        .catch { t ->
                            AppLog.w(TAG, "observe error: ${t::class.simpleName}: ${t.message}")
                            onEnsureFailure(t)
                        }
                        .collect { info -> _state.update { state -> state.fromDb(info) } }
                }

                // Database-first: ask the service ONLY if there is no record in the database
                // (or a known artist is still missing); on a miss the result is cached and
                // the cache write re-triggers the stream. No-op inside when already cached.
                // [forceRefresh] (Refresh button) always re-requests from the service, bypassing cache.
                if (forceRefresh || needsService(track)) {
                    AppLog.d(TAG, "ask service for track '${track.id}' (forceRefresh=$forceRefresh)")
                    try {
                        // Service errors are returned as Result.failure by the repository...
                        getLyrics.ensureLoaded(track, forceRefresh = forceRefresh)
                            .onFailure { error -> onEnsureFailure(error) }
                        // ...but a thrown exception must ALSO clear loading + surface the error.
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        AppLog.w(TAG, "ensureLoaded threw: ${t::class.simpleName}: ${t.message}")
                        onEnsureFailure(t)
                    }
                } else {
                    AppLog.d(TAG, "record already in DB -> no service call for track '${track.id}'")
                    _state.update { it.copy(isLoading = false, error = null) }
                }
            } catch (e: CancellationException) {
                throw e // structural cancellation: don't touch state, don't swallow
            } catch (t: Throwable) {
                // last-resort: never hang the screen on `isLoading`
                AppLog.w(TAG, "loadLyrics failed: ${t::class.simpleName}: ${t.message}")
                onEnsureFailure(t)
            }
        }
    }

    /**
     * `true` if the database has NO record for [track], or the record names an
     * artist whose author info isn't cached yet. Mirrors the repository's own
     * `isFullyCached`, so the explicit check never suppresses a top-up.
     */
    private suspend fun needsService(track: Track): Boolean = try {
        val info = getLyrics.observe(track).firstOrNull() ?: return true    // no record in DB
        val artistName = info.song.artistName?.takeIf { it.isNotBlank() } ?: return false
        info.artist == null                                                 // artist known but not cached
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        // If the DB check itself fails, be safe and ask the service rather than hang.
        AppLog.w(TAG, "needsService check failed: ${t.message}; assuming service needed")
        true
    }

    private fun onEnsureFailure(error: Throwable) {
        AppLog.w(TAG, "service error: ${error::class.simpleName}: ${error.message ?: "Failed to load song info"}")
        _state.update { state ->
            // Always clear loading; surface an error only if the database produced nothing to show.
            if (state.data == null) {
                state.copy(isLoading = false, error = error.message ?: "Failed to load song info")
            } else {
                state.copy(isLoading = false, error = null)
            }
        }
    }

    /** Map a database emission to UI; never injects data fetched outside the database. */
    private fun LyricsUiState.fromDb(info: SongWithArtist?): LyricsUiState {
        if (info == null) return this // nothing cached yet; keep current state
        val song = info.song
        val lyrics = LyricsItem(
            trackId = song.id,
            trackTitle = song.title,
            artistName = song.artistName ?: info.artist?.name.orEmpty(),
            text = song.lyricsPlain.orEmpty(),
        )
        return copy(isLoading = false, data = lyrics, song = song, artist = info.artist, error = null)
    }

    private suspend fun resolveTrack(trackId: String): Track {
        val tracks = try {
            musicRepository.observeTracks().firstOrNull().orEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            AppLog.w(TAG, "observeTracks failed: ${t.message}; using fallback track")
            emptyList()
        }
        return tracks.firstOrNull { it.id == trackId }
            ?: Track(id = trackId, title = "", artist = "", uri = "", folder = "")
    }

    private companion object {
        const val TAG = "LyricsVM"
    }
}
