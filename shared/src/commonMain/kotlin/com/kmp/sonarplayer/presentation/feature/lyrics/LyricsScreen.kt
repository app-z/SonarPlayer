package com.kmp.sonarplayer.presentation.feature.lyrics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmp.sonarplayer.domain.model.LyricsItem
import com.kmp.sonarplayer.presentation.core.ObserveAsEvents
import com.kmp.sonarplayer.presentation.core.SonarPlayerTheme
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsRoute(
    onBack: () -> Unit,
    trackId: String? = null,
    viewModel: LyricsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ObserveAsEvents(flow = viewModel.effects) { effect ->
        when (effect) {
            LyricsEffect.NavigateBack -> onBack()
        }
    }

    LyricsScreen(state = state, onEvent = viewModel::onEvent, trackId = trackId)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsScreen(
    state: LyricsUiState,
    onEvent: (LyricsEvent) -> Unit,
    /** When set, entering the screen triggers [LyricsEvent.LoadLyrics] (DB-first; internet + cache on a miss). */
    trackId: String? = null,
) {
    // On entering the screen, load song + artist info.
    if (trackId != null) {
        LaunchedEffect(trackId) {
            onEvent(LyricsEvent.LoadLyrics(trackId))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lyrics") },
                navigationIcon = {
                    IconButton(onClick = { onEvent(LyricsEvent.OnBackClick) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Force re-request / update song info from the service (bypass cache).
                    IconButton(
                        onClick = { onEvent(LyricsEvent.Refresh) },
                        enabled = trackId != null && !state.isLoading,
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                },
            )
        }
    ) { padding ->
        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            state.error != null -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = state.error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
                FilledTonalButton(
                    onClick = { onEvent(LyricsEvent.Retry) },
                    modifier = Modifier.padding(top = 16.dp),
                ) {
                    Text("Retry")
                }
            }

            else -> {
                val lyrics = state.data
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (lyrics != null) {
                        Text(
                            text = lyrics.trackTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = lyrics.artistName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 24.dp),
                        )

                        ArtistInfoSection(artist = state.artist)

                        if (lyrics.text.isBlank()) {
                            EmptyLyrics()
                        } else {
                            Text(
                                text = lyrics.text,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        EmptyLyrics()
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistInfoSection(artist: com.kmp.sonarplayer.domain.model.ArtistInfo?) {
    if (artist == null) return
    val country = artist.country?.takeIf { it.isNotBlank() }
    val genres = artist.genres.filter { it.isNotBlank() }
    val bio = artist.bio?.takeIf { it.isNotBlank() }
    if (country == null && genres.isEmpty() && bio == null) return

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val subtitle = buildList {
            if (country != null) add(country)
            if (genres.isNotEmpty()) add(genres.take(3).joinToString(", "))
        }.joinToString(" · ")
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (bio != null) {
            Text(
                text = bio,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun EmptyLyrics() {
    Text(
        text = "No lyrics available",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
    )
}

@Preview
@Composable
fun LyricsScreenPreview() {
    SonarPlayerTheme {
        LyricsScreen(
            state = LyricsUiState(
                data = LyricsItem(
                    trackId = "1",
                    trackTitle = "Electric Dream Soul",
                    artistName = "Zaro",
                    text = """
                        City lights fade out
                        We chase the sound of silence

                        Electric dreams inside
                        A world without a reason

                        Hold on, hold on
                        We run until the morning
                    """.trimIndent(),
                )
            ),
            onEvent = {},
        )
    }
}

@Preview
@Composable
fun LyricsScreenEmptyPreview() {
    SonarPlayerTheme {
        LyricsScreen(state = LyricsUiState(), onEvent = {})
    }
}
