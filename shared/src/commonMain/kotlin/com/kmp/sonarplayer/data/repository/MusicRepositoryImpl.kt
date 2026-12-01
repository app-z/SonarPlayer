package com.kmp.sonarplayer.data.repository

import com.kmp.sonarplayer.data.DeviceMusicScanner
import com.kmp.sonarplayer.domain.model.AudioFolder
import com.kmp.sonarplayer.domain.model.Playlist
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.domain.repository.MusicRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MusicRepositoryImpl(
    private val scanner: DeviceMusicScanner,
) : MusicRepository {

    private val tracks = MutableStateFlow<List<Track>>(emptyList())
    private val refreshMutex = Mutex()

    override fun observeTracks(): Flow<List<Track>> = tracks.asStateFlow()

    override fun observeFolders(): Flow<List<AudioFolder>> =
        tracks.map { list ->
            list.groupBy { it.folder }
                .map { (name, items) -> AudioFolder(name = name, path = name, trackCount = items.size) }
                .sortedBy { it.name.lowercase() }
        }

    override fun observePlaylists(): Flow<List<Playlist>> =
        tracks.map { list ->
            val playlists = mutableListOf<Playlist>()
            if (list.isNotEmpty()) {
                playlists += Playlist(
                    id = "all",
                    title = "All tracks",
                    subtitle = "${list.size} tracks",
                    tracks = list,
                )
            }
            list.groupBy { it.folder }
                .entries
                .sortedBy { it.key.lowercase() }
                .forEach { (folder, items) ->
                    playlists += Playlist(
                        id = "folder:$folder",
                        title = folder,
                        subtitle = "${items.size} tracks",
                        tracks = items,
                    )
                }
            playlists
        }

    override suspend fun refresh(): Result<Unit> = refreshMutex.withLock {
        runCatching { tracks.value = scanner.scanAudio() }
    }

    override suspend fun hasAudioPermission(): Boolean = true
}
