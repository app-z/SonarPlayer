package com.kmp.sonarplayer.presentation.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.domain.usecase.GetPlaylistsUseCase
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

class HomeViewModel(
    private val getTracks: GetTracksUseCase,
    private val getPlaylists: GetPlaylistsUseCase,
    private val refreshLibrary: RefreshLibraryUseCase,
    private val musicPlayer: MusicPlayerController,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState(isLoading = true))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val _effects = Channel<HomeEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            getTracks().collect { tracks -> _state.update { it.copy(isLoading = false, tracks = tracks, error = null) } }
        }
        viewModelScope.launch {
            getPlaylists().collect { playlists -> _state.update { it.copy(playlists = playlists) } }
        }
        onEvent(HomeEvent.Refresh)
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.Refresh -> viewModelScope.launch {
                _state.update { it.copy(isLoading = it.tracks.isEmpty()) }
                refreshLibrary()
                    .onSuccess { _state.update { it.copy(isLoading = false, error = null) } }
                    .onFailure { t -> _state.update { it.copy(isLoading = false, error = t.message ?: "Failed to scan device") } }
            }

            is HomeEvent.SelectChip -> _state.update { it.copy(selectedChip = event.chip) }

            is HomeEvent.PlayTrack -> {
                val queue = _state.value.filteredTracks.ifEmpty { _state.value.tracks }
                musicPlayer.playTrack(event.track, queue)
                _effects.trySend(HomeEffect.OpenPlayer)
            }

            is HomeEvent.OpenPlaylist -> _effects.trySend(HomeEffect.OpenPlaylist(event.playlist))
        }
    }
}
