package com.kmp.sonarplayer.presentation.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.sonarplayer.domain.usecase.GetAudioFoldersUseCase
import com.kmp.sonarplayer.domain.usecase.GetTracksUseCase
import com.kmp.sonarplayer.domain.usecase.RefreshLibraryUseCase
import com.kmp.sonarplayer.player.MusicPlayerController
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val getTracks: GetTracksUseCase,
    private val getAudioFolders: GetAudioFoldersUseCase,
    private val refreshLibrary: RefreshLibraryUseCase,
    private val musicPlayer: MusicPlayerController,
) : ViewModel() {

    private val _state = MutableStateFlow(LibraryUiState(isLoading = true))
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    private val _effects = Channel<LibraryEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            getTracks().collect { tracks -> _state.update { it.copy(isLoading = false, tracks = tracks) } }
        }
        viewModelScope.launch {
            getAudioFolders().collect { folders -> _state.update { it.copy(folders = folders) } }
        }
        onEvent(LibraryEvent.Refresh)
    }

    fun onEvent(event: LibraryEvent) {
        when (event) {
            LibraryEvent.Refresh -> viewModelScope.launch {
                refreshLibrary()
                    .onSuccess { _state.update { it.copy(isLoading = false, error = null) } }
                    .onFailure { t -> _state.update { it.copy(isLoading = false, error = t.message ?: "Failed to scan device") } }
            }

            is LibraryEvent.SetQuery -> _state.update { it.copy(query = event.query) }

            is LibraryEvent.PlayTrack -> {
                val queue = _state.value.filteredTracks.ifEmpty { _state.value.tracks }
                musicPlayer.playTrack(event.track, queue)
                _effects.trySend(LibraryEffect.OpenPlayer)
            }

            is LibraryEvent.PlayFolder -> {
                val tracks = _state.value.tracks.filter { it.folder == event.folder.name }
                if (tracks.isNotEmpty()) {
                    musicPlayer.setQueue(tracks, 0, autoPlay = true)
                    _effects.trySend(LibraryEffect.OpenPlayer)
                }
            }
        }
    }
}
