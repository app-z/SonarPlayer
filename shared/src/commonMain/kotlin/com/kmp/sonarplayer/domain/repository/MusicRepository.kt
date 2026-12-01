package com.kmp.sonarplayer.domain.repository

import com.kmp.sonarplayer.domain.model.AudioFolder
import com.kmp.sonarplayer.domain.model.Playlist
import com.kmp.sonarplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow

/** Source of music found on the device. */
interface MusicRepository {
    /** All audio tracks found across device storage (incl. `Download`, `Music`, ...). */
    fun observeTracks(): Flow<List<Track>>

    /** Folders that contain audio. */
    fun observeFolders(): Flow<List<AudioFolder>>

    /** Curated playlists derived from device content. */
    fun observePlaylists(): Flow<List<Playlist>>

    /** (Re)scan device storage for audio. */
    suspend fun refresh(): Result<Unit>

    /** Whether the app currently has permission to read audio. */
    suspend fun hasAudioPermission(): Boolean
}
