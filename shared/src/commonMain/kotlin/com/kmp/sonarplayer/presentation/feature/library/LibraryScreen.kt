package com.kmp.sonarplayer.presentation.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.presentation.core.ObserveAsEvents
import com.kmp.sonarplayer.presentation.core.SampleData
import com.kmp.sonarplayer.presentation.core.SonarPlayerTheme
import com.kmp.sonarplayer.presentation.feature.home.TrackRow
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryRoute(
    onNavigateToPlayer: () -> Unit,
    onOpenLyrics: (Track) -> Unit = {},
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ObserveAsEvents(flow = viewModel.effects) { effect ->
        when (effect) {
            LibraryEffect.OpenPlayer -> onNavigateToPlayer()
        }
    }

    LibraryScreen(state = state, onEvent = viewModel::onEvent, onOpenLyrics = onOpenLyrics)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onOpenLyrics: (Track) -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Your Library", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { onEvent(LibraryEvent.Refresh) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh library")
                    }
                },
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item(key = "search") {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { onEvent(LibraryEvent.SetQuery(it)) },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    placeholder = { Text("Search tracks & folders") },
                    singleLine = true,
                )
            }

            if (state.folders.isNotEmpty()) {
                item(key = "folders-title") {
                    Text(
                        "Folders",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                    )
                }
                item(key = "folders-row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.folders, key = { it.path }) { folder ->
                            FolderChip(folder.name, folder.trackCount) { onEvent(LibraryEvent.PlayFolder(folder)) }
                        }
                    }
                }
            }

            item(key = "tracks-title") {
                Text(
                    "All tracks",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                )
            }

            val tracks = state.filteredTracks
            if (tracks.isEmpty()) {
                item(key = "empty") {
                    Text(
                        if (state.isLoading) "Scanning device…" else "No tracks found.",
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
                        onClick = { onEvent(LibraryEvent.PlayTrack(track)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderChip(name: String, count: Int, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .size(width = 130.dp, height = 96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Folder, contentDescription = null)
        }
        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
        Text("$count tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
    }
}

@Preview
@Composable
fun LibraryScreenPreview() {
    SonarPlayerTheme {
        LibraryScreen(
            state = LibraryUiState(tracks = SampleData.tracks, folders = SampleData.folders),
            onEvent = {},
        )
    }
}
