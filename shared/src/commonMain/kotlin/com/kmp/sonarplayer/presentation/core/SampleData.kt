package com.kmp.sonarplayer.presentation.core

import com.kmp.sonarplayer.domain.model.AudioFolder
import com.kmp.sonarplayer.domain.model.PlaybackState
import com.kmp.sonarplayer.domain.model.Playlist
import com.kmp.sonarplayer.domain.model.Track

/** Sample content used by `@Preview`s and empty states. */
object SampleData {
    val tracks = listOf(
        Track("1", "City Lights", "Kei Onyx", "sample://1", "Midnight Flow", 222_000, "Midnight Flow"),
        Track("2", "Falling Fast", "Tyler Cruz", "sample://2", "Midnight Flow", 188_000, "Midnight Flow"),
        Track("3", "Electric Dream Soul", "Zaro", "sample://3", "Midnight Flow", 236_000, "Midnight Flow"),
        Track("4", "Gravity Dreams", "Luna", "sample://4", "Midnight Flow", 252_000, "Midnight Flow"),
        Track("5", "Lost in Tokyo", "Vira Amane", "sample://5", "Download", 200_000, "Trending Now"),
        Track("6", "Lover's Dream", "Tyler Cruz", "sample://6", "Download", 214_000, "Trending Now"),
        Track("7", "Backseat Bounce", "Kei Onyx", "sample://7", "Music", 176_000, "Trending Now"),
    )

    val playlists = listOf(
        Playlist("midnight-flow", "Midnight Flow", "Chill beats for late night sessions", tracks.take(4)),
        Playlist("ethereal-energy", "Ethereal Energy", "Vibe with futuristic electronic soundscapes", tracks.subList(4, 7)),
        Playlist("noir-motion", "Noir Motion", "Moody tracks for your night rides", tracks.take(2)),
    )

    val folders = listOf(
        AudioFolder("Download", "Download", 12),
        AudioFolder("Music", "Music", 34),
        AudioFolder("Midnight Flow", "Midnight Flow", 28),
    )

    val playbackState = PlaybackState(
        currentTrack = tracks[2],
        isPlaying = true,
        isPrepared = true,
        positionMs = 84_000,
        durationMs = 236_000,
        queue = tracks.take(4),
        queueIndex = 2,
    )
}
