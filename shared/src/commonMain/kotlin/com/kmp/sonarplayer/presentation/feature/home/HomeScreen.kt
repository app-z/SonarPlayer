package com.kmp.sonarplayer.presentation.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeRoute(
    onNavigateToPlayer: () -> Unit,
    onNavigateToPlaylist: (Playlist) -> Unit,
    onOpenLyrics: (Track) -> Unit = {},
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ObserveAsEvents(flow = viewModel.effects) { effect ->
        when (effect) {
            HomeEffect.OpenPlayer -> onNavigateToPlayer()
            is HomeEffect.OpenPlaylist -> onNavigateToPlaylist(effect.playlist)
        }
    }

    HomeScreen(state = state, onEvent = viewModel::onEvent, onOpenLyrics = onOpenLyrics)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    onOpenLyrics: (Track) -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SonarPlayer", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { onEvent(HomeEvent.Refresh) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh library")
                    }
                },
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

                state.tracks.isEmpty() && state.playlists.isEmpty() -> EmptyLibrary(
                    modifier = Modifier.align(Alignment.Center),
                    onRefresh = { onEvent(HomeEvent.Refresh) },
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    // Filter chips (template: Chill / Workout / Focus)
                    item(key = "chips") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(HOME_CHIPS) { chip ->
                                FilterChip(
                                    selected = state.selectedChip == chip,
                                    onClick = { onEvent(HomeEvent.SelectChip(chip)) },
                                    label = { Text(chip) },
                                )
                            }
                        }
                    }

                    // Section: For You
                    if (state.playlists.isNotEmpty()) {
                        item(key = "for-you-title") {
                            SectionTitle("For You", modifier = Modifier.padding(top = 12.dp))
                        }
                        item(key = "for-you-row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.playlists, key = { it.id }) { playlist ->
                                    PlaylistCard(playlist) { onEvent(HomeEvent.OpenPlaylist(playlist)) }
                                }
                            }
                        }
                    }

                    // Section: Trending Now
                    item(key = "trending-title") {
                        SectionTitle("Trending Now", modifier = Modifier.padding(top = 20.dp))
                    }
                    val tracks = state.filteredTracks
                    if (tracks.isEmpty()) {
                        item(key = "no-results") {
                            Text(
                                "No tracks match “${state.selectedChip}”.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        items(tracks, key = { it.id + it.uri }) { track ->
                            TrackRow(
                                track = track,
                                onLyricsClick = { onOpenLyrics(track) },
                                onClick = { onEvent(HomeEvent.PlayTrack(track)) },
                            )
                        }
                    }
                }
            }

            state.error?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun PlaylistCard(playlist: Playlist, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .size(width = 150.dp, height = 190.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(126.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        }
        Column {
            Text(playlist.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                playlist.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    onLyricsClick: () -> Unit = {},
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Text(track.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                "${track.artist} · ${track.folder}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            formatDuration(track.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
        // Lyrics button on the right of every track row.
        IconButton(onClick = onLyricsClick) {
            Icon(Icons.Filled.Lyrics, contentDescription = "Lyrics")
        }
    }
}

@Composable
private fun EmptyLibrary(modifier: Modifier, onRefresh: () -> Unit) {
    Column(modifier = modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(48.dp))
        Text(
            "No music found",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            "Add audio to Download or another folder and pull to refresh.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        androidx.compose.material3.TextButton(onClick = onRefresh, modifier = Modifier.padding(top = 8.dp)) {
            Text("Refresh")
        }
    }
}

@Preview
@Composable
fun HomeScreenPreview() {
    SonarPlayerTheme {
        HomeScreen(
            state = HomeUiState(tracks = SampleData.tracks, playlists = SampleData.playlists),
            onEvent = {},
        )
    }
}

@Preview
@Composable
fun HomeScreenEmptyPreview() {
    SonarPlayerTheme {
        HomeScreen(state = HomeUiState(isLoading = false), onEvent = {})
    }
}
