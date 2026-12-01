package com.kmp.sonarplayer.presentation.feature.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmp.sonarplayer.domain.model.Playlist
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.presentation.core.ObserveAsEvents
import com.kmp.sonarplayer.presentation.core.SampleData
import com.kmp.sonarplayer.presentation.core.SonarPlayerTheme
import com.kmp.sonarplayer.presentation.core.formatDuration
import com.kmp.sonarplayer.presentation.feature.home.TrackRow
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistRoute(
    playlist: Playlist,
    onBack: () -> Unit,
    onNavigateToPlayer: () -> Unit,
    onOpenLyrics: (Track) -> Unit = {},
    viewModel: PlaylistViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(playlist) { viewModel.setPlaylist(playlist) }

    ObserveAsEvents(flow = viewModel.effects) { effect ->
        when (effect) {
            PlaylistEffect.OpenPlayer -> onNavigateToPlayer()
        }
    }

    PlaylistScreen(state = state, onEvent = viewModel::onEvent, onBack = onBack, onOpenLyrics = onOpenLyrics)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    state: PlaylistUiState,
    onEvent: (PlaylistEvent) -> Unit,
    onBack: () -> Unit = {},
    onOpenLyrics: (Track) -> Unit = {},
) {
    val playlist = state.playlist
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(playlist?.title.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Header
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(48.dp))
                }
                Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(playlist?.title.orEmpty(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    val totalMs = state.tracks.sumOf { it.durationMs }
                    Text(
                        "${state.tracks.size} tracks" + if (totalMs > 0) " · ${formatDuration(totalMs)}" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            // Actions
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { onEvent(PlaylistEvent.PlayAll(shuffle = true)) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null)
                    Text("Shuffle", modifier = Modifier.padding(start = 8.dp))
                }
                Button(onClick = { onEvent(PlaylistEvent.PlayAll(shuffle = false)) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text("Play", modifier = Modifier.padding(start = 8.dp))
                }
            }

            // Tracks
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(top = 12.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                items(state.tracks, key = { it.id + it.uri }) { track ->
                    TrackRow(
                        track = track,
                        onLyricsClick = { onOpenLyrics(track) },
                        onClick = { onEvent(PlaylistEvent.PlayTrack(track)) },
                    )
                }
            }
        }
    }
}

@Preview
@Composable
fun PlaylistScreenPreview() {
    SonarPlayerTheme {
        PlaylistScreen(
            state = PlaylistUiState(playlist = SampleData.playlists.first()),
            onEvent = {},
        )
    }
}
