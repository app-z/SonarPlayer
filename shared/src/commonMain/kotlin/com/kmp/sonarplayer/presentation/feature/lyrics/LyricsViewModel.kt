package com.kmp.sonarplayer.presentation.feature.lyrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.sonarplayer.domain.usecase.GetLyricsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LyricsViewModel(
    private val getLyrics: GetLyricsUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(LyricsUiState())
    val state: StateFlow<LyricsUiState> = _state.asStateFlow()

    private val _effects = Channel<LyricsEffect>(Channel.BUFFERED)
    val effects: Flow<LyricsEffect> = _effects.receiveAsFlow()

    private var lastTrackId: String? = null

    fun onEvent(event: LyricsEvent) {
        when (event) {
            is LyricsEvent.LoadLyrics -> loadLyrics(event.trackId)
            LyricsEvent.Retry -> lastTrackId?.let(::loadLyrics)
            LyricsEvent.OnBackClick -> _effects.trySend(LyricsEffect.NavigateBack)
        }
    }

    private fun loadLyrics(trackId: String) {
        lastTrackId = trackId
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            getLyrics(trackId)
                .onSuccess { item ->
                    _state.update { it.copy(isLoading = false, data = item, error = null) }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(isLoading = false, data = null, error = error.message ?: "Failed to load lyrics")
                    }
                }
        }
    }
}
