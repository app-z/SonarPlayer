package com.kmp.sonarplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import com.kmp.sonarplayer.domain.model.Playlist
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.player.MusicPlayerController
import com.kmp.sonarplayer.presentation.core.ObserveAsEvents
import com.kmp.sonarplayer.presentation.core.SonarPlayerTheme
import com.kmp.sonarplayer.presentation.feature.home.HomeRoute
import com.kmp.sonarplayer.presentation.feature.library.LibraryRoute
import com.kmp.sonarplayer.presentation.feature.lyrics.LyricsRoute
import com.kmp.sonarplayer.presentation.feature.player.PlayerRoute
import com.kmp.sonarplayer.presentation.feature.playlist.PlaylistRoute
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private sealed interface Screen {
    data object Home : Screen
    data object Library : Screen
    data class PlaylistDetail(val playlist: com.kmp.sonarplayer.domain.model.Playlist) : Screen
    data object Player : Screen
    data class Lyrics(val trackId: String) : Screen
}

private enum class TopLevel { HOME, LIBRARY }

@Composable
fun App() {
    SonarPlayerTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            SonarPlayerApp()
        }
    }
}

@Composable
private fun SonarPlayerApp() {
    var stack by remember { mutableStateOf(listOf<Screen>(Screen.Home)) }
    val current = stack.last()
    val musicPlayer = koinInject<MusicPlayerController>()
    val playback by musicPlayer.state.collectAsStateWithLifecycle()

    fun push(screen: Screen) { stack = stack + screen }
    fun pop() { if (stack.size > 1) stack = stack.dropLast(1) }
    fun openLyrics(track: Track) { push(Screen.Lyrics(track.id)) }

    val topLevel = when (current) {
        Screen.Library -> TopLevel.LIBRARY
        else -> TopLevel.HOME
    }

    Scaffold(
        bottomBar = {
            Column {
                // Mini player (template: Now Playing bar)
                if (playback.hasTrack && current !is Screen.Player) {
                    MiniPlayer(
                        track = playback.currentTrack?.title.orEmpty(),
                        artist = playback.currentTrack?.artist.orEmpty(),
                        isPlaying = playback.isPlaying,
                        onToggle = musicPlayer::togglePlayPause,
                        onOpen = { push(Screen.Player) },
                    )
                }
                NavigationBar {
                    NavigationBarItem(
                        selected = topLevel == TopLevel.HOME,
                        onClick = { stack = listOf(Screen.Home) },
                        icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                        label = { Text("Home") },
                    )
                    NavigationBarItem(
                        selected = topLevel == TopLevel.LIBRARY,
                        onClick = { stack = listOf(Screen.Library) },
                        icon = { Icon(Icons.Filled.LibraryMusic, contentDescription = "Library") },
                        label = { Text("Library") },
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (val screen = current) {
                Screen.Home -> HomeRoute(
                    onNavigateToPlayer = { push(Screen.Player) },
                    onNavigateToPlaylist = { push(Screen.PlaylistDetail(it)) },
                    onOpenLyrics = ::openLyrics,
                )

                Screen.Library -> LibraryRoute(
                    onNavigateToPlayer = { push(Screen.Player) },
                    onOpenLyrics = ::openLyrics,
                )

                is Screen.PlaylistDetail -> PlaylistRoute(
                    playlist = screen.playlist,
                    onBack = { pop() },
                    onNavigateToPlayer = { push(Screen.Player) },
                    onOpenLyrics = ::openLyrics,
                )

                Screen.Player -> PlayerRoute(onBack = { pop() })

                is Screen.Lyrics -> LyricsRoute(
                    onBack = { pop() },
                    trackId = screen.trackId,
                )
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    track: String,
    artist: String,
    isPlaying: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Text(track, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        IconButton(onClick = onToggle) {
            Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = if (isPlaying) "Pause" else "Play")
        }
    }
}
