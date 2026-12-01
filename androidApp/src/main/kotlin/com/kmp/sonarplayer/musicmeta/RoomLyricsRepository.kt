package com.kmp.sonarplayer.musicmeta

import android.content.Context
import android.net.Uri
import android.util.Log
import com.kmp.sonarplayer.data.musicmeta.MusicMetaEnricher
import com.kmp.sonarplayer.domain.model.ArtistInfo
import com.kmp.sonarplayer.domain.model.SongInfo
import com.kmp.sonarplayer.domain.model.SongWithArtist
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.domain.repository.LyricsRepository
import com.kmp.sonarplayer.domain.repository.LyricsNotAvailableException
import com.landofoz.musicmeta.ArtistProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Android [LyricsRepository] backed by the Room [MusicMetaDatabase] (`songs` + `artists`).
 *
 * Behavior on entering the screen:
 *  1. **Database first**: observe `songs` + `artists`; Room re-emits on every change -> UI updates.
 *  2. **On a cache miss** ([ensureSongAndArtist]): if song/artist info isn't cached,
 *     load from the internet via [MusicMetaEnricher] (musicmeta -> MusicBrainz/LRCLIB/Wikipedia/...)
 *     and **cache the result in Room**; the cache write re-triggers the observation.
 *
 * Songs are keyed by `queryKey = track.id`.
 */
class RoomLyricsRepository(
    private val appContext: Context,
    private val db: MusicMetaDatabase,
    private val enricher: MusicMetaEnricher,
) : LyricsRepository {

    /** Reactive song + artist from the database; re-emits when `songs`/`artists` change. */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSongAndArtist(track: Track): Flow<SongWithArtist?> =
        db.songDao().observeByQueryKey(track.id)
            .flatMapLatest { song ->
                if (song == null) {
                    flowOf(null)
                } else {
                    val artistName = song.artistName?.takeIf { it.isNotBlank() }
                    if (artistName == null) {
                        flowOf(SongWithArtist(song = song.toDomain(), artist = null))
                    } else {
                        db.artistDao().observeByName(artistName).map { artist ->
                            SongWithArtist(song = song.toDomain(), artist = artist?.toDomain())
                        }
                    }
                }
            }

    /** Database-first; on a miss, load from the internet and cache in Room. [forceRefresh] bypasses the cache. */
    override suspend fun ensureSongAndArtist(track: Track, forceRefresh: Boolean): Result<Unit> = try {
        val cached = !forceRefresh && isFullyCached(track.id)
        Log.d(TAG, "ensureSongAndArtist in: id='${track.id}' title='${track.title}' artist='${track.artist}' uri='${track.uri}' cached=$cached forceRefresh=$forceRefresh")
        if (!cached) {
            val lookup = fetchFromInternet(track, forceRefresh)
            val songEntity = buildSongEntity(deviceTrack = track, lookup = lookup)
            Log.d(
                TAG,
                "service result -> cache: title='${songEntity.title}' artist='${songEntity.artist}' album='${songEntity.album}' " +
                    "lyricsPlain=${!songEntity.lyricsPlain.isNullOrBlank()}(${songEntity.lyricsPlain?.length ?: 0}ch) " +
                    "lyricsSynced=${!songEntity.lyricsSynced.isNullOrBlank()}(${songEntity.lyricsSynced?.length ?: 0}ch) " +
                    "instrumental=${songEntity.lyricsInstrumental} artistInfo=${lookup.artist != null}",
            )

            // Nothing identified and nothing local to cache -> report honestly, don't write junk.
            if (songEntity.title.isNullOrBlank() && songEntity.artist.isNullOrBlank() &&
                db.songDao().findByQueryKey(track.id) == null
            ) {
                throw LyricsNotAvailableException("No song info found for track '${track.id}'")
            }

            db.songDao().upsert(songEntity)                                  // cache song
            lookup.artist?.toArtistEntity()?.let { db.artistDao().upsert(it) } // cache author
        }
        Log.d(TAG, "ensureSongAndArtist out: success id='${track.id}'")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        Log.w(TAG, "ensureSongAndArtist out: FAILURE id='${track.id}' ${t.javaClass.simpleName}: ${t.message}")
        Result.failure(t)
    }

    // ---------------- internals ----------------

    private companion object {
        private const val TAG = "LyricsRepo"

        /** Device scanner placeholder for a missing artist tag; never sent to the service. */
        const val UNKNOWN_ARTIST = "Unknown artist"
    }

    /** Song cached AND (no artist known OR artist cached). */
    private suspend fun isFullyCached(trackId: String): Boolean {
        val song = db.songDao().findByQueryKey(trackId) ?: return false
        val artistName = song.artistName?.takeIf { it.isNotBlank() } ?: return true
        return db.artistDao().findByName(artistName) != null
    }

    /**
     * Load song + author info from the internet (musicmeta).
     *
     * Query key when there is no database record:
     *  1. **by tag from the mp3/audio file** — title/artist/album read locally from [Track.uri]
     *     ([MusicMetaEnricher.requestByMp3Tags]); nothing is invented;
     *  2. **if there is no tag — by file name** ([MusicMetaEnricher.requestByFileName]); the real
     *     display name from the provider/filesystem is preferred (extension stripped, `_`->` `,
     *     leading track number removed, `Artist - Title` split attempted), then `artist - title`.
     */
    private suspend fun fetchFromInternet(track: Track, forceRefresh: Boolean = false): MusicMetaEnricher.MusicMetaLookup =
        withContext(Dispatchers.IO) {
            val title = track.title.trim()
            val artist = track.artist.trim()
                .takeIf { it.isNotBlank() && !it.equals(UNKNOWN_ARTIST, ignoreCase = true) }
            val uri = track.uri.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }

            // Real file name from the provider/filesystem; fall back to track title if unknown.
            val fileName = uri
                ?.let { MusicMetaEnricher.displayName(appContext, it) }
                ?.takeIf { it.isNotBlank() }
                ?: title.takeIf { it.isNotBlank() }

            Log.d(TAG, "fetchFromInternet in: id='${track.id}' uri=${uri ?: "null"} fileName='${fileName ?: ""}' title='$title' artist='${artist ?: ""}'")

            // 1) prefer reading real audio tags from the local mp3/audio file, then enriching.
            val byTags = uri?.let { rawUri ->
                try {
                    enricher.requestByMp3Tags(
                        context = appContext,
                        uri = rawUri,
                        fileName = fileName,
                        forceRefresh = forceRefresh,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.w(TAG, "requestByMp3Tags threw ${t.javaClass.simpleName}: ${t.message} -> fall back to file name")
                    null // fall back to a file-name query
                }
            }
            // Only short-circuit if the tag-based request actually produced song/artist data.
            if (byTags != null && (byTags.track != null || byTags.artist != null)) {
                Log.d(TAG, "fetchFromInternet out via BY_TAGS: track=${byTags.track != null} artist=${byTags.artist != null} title='${byTags.track?.title}' artist='${byTags.track?.artist}'")
                return@withContext byTags
            }
            Log.d(TAG, "no usable mp3 tag -> fall back to requestByFileName")

            // 2) no usable tag -> ask the service by FILE NAME (then artist-title/title/artist).
            val query = fileName
                ?: when {
                    artist != null && title.isNotBlank() -> "$artist - $title"
                    title.isNotBlank() -> title
                    artist != null -> artist
                    else -> null
                }
            require(!query.isNullOrBlank()) { "No tag / file name / title / artist to query" }
            Log.d(TAG, "fetchFromInternet out via BY_FILE_NAME query='$query'")
            enricher.requestByFileName(query, forceRefresh = forceRefresh).also { Log.d(TAG, "requestByFileName out: track=${it.track != null} artist=${it.artist != null}") }
        }

    private fun buildSongEntity(
        deviceTrack: Track,
        lookup: MusicMetaEnricher.MusicMetaLookup,
    ): SongEntity {
        val profile = lookup.track
        val artistProfile = lookup.artist

        val artistName = profile?.artist?.takeIf { it.isNotBlank() }
            ?: deviceTrack.artist.takeIf { it.isNotBlank() && !it.equals(UNKNOWN_ARTIST, ignoreCase = true) }
            ?: artistProfile?.name?.takeIf { it.isNotBlank() }

        return SongEntity(
            queryKey = deviceTrack.id,
            cacheSource = "MUSICMETA",
            title = profile?.title?.takeIf { it.isNotBlank() } ?: deviceTrack.title.takeIf { it.isNotBlank() },
            artist = artistName,
            album = profile?.trackMetadata?.albumTitle?.takeIf { it.isNotBlank() } ?: deviceTrack.album,
            durationMs = profile?.trackMetadata?.durationMs ?: deviceTrack.durationMs.takeIf { it > 0 },
            genres = profile?.genres?.joinToString(", ") { it.name },
            lyricsPlain = profile?.lyrics?.plainLyrics,
            lyricsSynced = profile?.lyrics?.syncedLyrics,
            lyricsInstrumental = profile?.lyrics?.isInstrumental,
            musicBrainzId = profile?.identifiers?.musicBrainzId,
            isrc = profile?.identifiers?.isrc,
            wikidataId = profile?.identifiers?.wikidataId,
            canonicalStatus = profile?.canonicalStatus?.name,
            artistName = artistName?.let { normalize(it) },
            fetchedAtMs = nowMs(),
        )
    }

    private fun ArtistProfile.toArtistEntity(): ArtistEntity = ArtistEntity(
        name = normalize(name),
        bio = bio?.text,
        bioSource = bio?.source,
        genres = genres.joinToString(", ") { it.name },
        country = country,
        photoUrl = photo?.url,
        musicBrainzId = identifiers.musicBrainzId,
        wikidataId = identifiers.wikidataId,
        members = members.joinToString("; ") { m -> m.name + (m.role?.let { r -> " ($r)" } ?: "") },
        canonicalStatus = canonicalStatus.name,
        fetchedAtMs = nowMs(),
    )

    // ---------------- mapping to shared domain ----------------

    private fun SongEntity.toDomain(): SongInfo = SongInfo(
        id = queryKey,
        title = title.orEmpty(),
        artistName = artist,
        album = album,
        durationMs = durationMs,
        genres = genres.splitList(", "),
        lyricsPlain = lyricsPlain,
        lyricsSynced = lyricsSynced,
        lyricsInstrumental = lyricsInstrumental,
        musicBrainzId = musicBrainzId,
        isrc = isrc,
        wikidataId = wikidataId,
        fetchedAtMs = fetchedAtMs,
    )

    private fun ArtistEntity.toDomain(): ArtistInfo = ArtistInfo(
        name = name,
        bio = bio,
        bioSource = bioSource,
        genres = genres.splitList(", "),
        country = country,
        photoUrl = photoUrl,
        musicBrainzId = musicBrainzId,
        wikidataId = wikidataId,
        members = members.splitList("; "),
        canonicalStatus = canonicalStatus,
        fetchedAtMs = fetchedAtMs,
    )

    private fun String?.splitList(separator: String): List<String> =
        this?.split(separator)?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()

    private fun nowMs(): Long = System.currentTimeMillis()

    private fun normalize(s: String?): String =
        s?.trim()?.lowercase()?.replace(Regex("\\s+"), " ").orEmpty()
}
