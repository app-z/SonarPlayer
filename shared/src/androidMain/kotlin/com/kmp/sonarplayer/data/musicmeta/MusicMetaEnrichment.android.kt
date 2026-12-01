package com.kmp.sonarplayer.data.musicmeta

import android.content.ContentResolver
import android.util.Log
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.landofoz.musicmeta.ArtistProfile
import com.landofoz.musicmeta.EnrichmentEngine
import com.landofoz.musicmeta.artistProfile
import com.landofoz.musicmeta.EnrichmentRequest
import com.landofoz.musicmeta.EnrichmentType
import com.landofoz.musicmeta.TrackProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android-only wrapper around the `musicmeta` Kotlin library
 * (`io.github.famesjranko:musicmeta-core`, package `com.landofoz.musicmeta`).
 *
 * NOTE: this `musicmeta` library is a *different* project from musicmeta.org
 * (MusicMeta Schema, a JSON-LD vocabulary). Nothing here reads or emits MusicMeta Schema.
 *
 * The wrapped [EnrichmentEngine] fans out to keyless providers incl. MusicBrainz + LRCLIB
 * (see the library's own docs for its provider list / rate limits / attribution terms).
 *
 * Request semantics implemented here (the library itself has no filename input):
 *  - request by FILE NAME: extension is stripped, `_` -> ` `, a leading track number is removed,
 *    and a best-effort `Artist - Title` split is attempted. Full song data requires BOTH
 *    title + artist; a bare name with no `Artist - Title` split yields artist-only data.
 *  - request by MP3 TAGS: if the file has readable tags (ID3 etc. via [MediaMetadataRetriever]),
 *    title/artist(+album-artist fallback)/album/duration are read and used; nothing is invented.
 *    `title` falls back to the file name only when no title tag exists but artist/album tags do.
 *
 * `musicmeta` needs no API key for its keyless providers; MusicBrainz/Wikimedia require a
 * contact in the User-Agent, supplied to [create]. See library docs re: commercial use & attribution.
 *
 * Add to Android only (already wired as `androidMain`-only): this class lives in `androidMain`.
 */
class MusicMetaEnricher private constructor(
    private val engine: EnrichmentEngine,
) {

    /** Track (song) data + author (artist) data for one query. */
    data class MusicMetaLookup(
        val query: MusicMetaQuery,
        /** musicmeta track enrichment ("данные о песне"); null if song can't be identified. */
        val track: TrackProfile?,
        /** musicmeta artist enrichment ("данные об авторе"); null if no artist name known. */
        val artist: ArtistProfile?,
    )

    /** Combined result: request by file name + (if tags exist) request by MP3 tags. */
    data class MusicMetaFileResult(
        val fileName: String?,
        /** Locally-read audio tags; null when no readable tags were found. */
        val tags: AudioFileTags?,
        /** Request made using ONLY the file name. */
        val byFileName: MusicMetaLookup,
        /** Request made using MP3 tags; null when no usable tags were found. */
        val byTags: MusicMetaLookup?,
    )

    /** What exactly was queried. */
    data class MusicMetaQuery(
        val mode: QueryMode,
        val title: String?,
        /** Artist for the track query; only set when known (musicmeta track needs title + artist). */
        val artist: String?,
        /** Name used for the artist ("данные об авторе") query; may differ from [artist]. */
        val artistQueryName: String?,
        val album: String?,
        val durationMs: Long?,
        /** Original file name the query was derived from, if any. */
        val sourceFileName: String?,
    )

    enum class QueryMode { BY_FILE_NAME, BY_TAGS }

    /** Locally read audio tags (never invented; absent keys stay null). */
    data class AudioFileTags(
        val title: String?,
        val artist: String?,
        val albumArtist: String?,
        val album: String?,
        val composer: String?,
        val genre: String?,
        val durationMs: Long?,
        val year: Int?,
    )

    // ---------------- musicmeta requests ----------------

    /**
     * Request musicmeta using ONLY a file name (no file access / no tag reading).
     *
     * Song + author data is returned when a `Artist - Title` split can be parsed from [fileName];
     * otherwise only artist data for the bare name is returned.
     */
    suspend fun requestByFileName(
        fileName: String,
        trackTypes: Set<EnrichmentType> = EnrichmentRequest.DEFAULT_TRACK_TYPES,
        artistTypes: Set<EnrichmentType> = EnrichmentRequest.DEFAULT_ARTIST_TYPES,
        forceRefresh: Boolean = false,
    ): MusicMetaLookup = withContext(Dispatchers.IO) {
        val query = queryFromFileName(fileName)
        Log.d(TAG, "requestByFileName -> service: fileName='$fileName' parsed=${query.summary()} forceRefresh=$forceRefresh")
        val result = enrich(query, trackTypes, artistTypes, forceRefresh)
        Log.d(TAG, "requestByFileName <- service: ${result.summary()}")
        result
    }

    /**
     * Request musicmeta using MP3/audio TAGS read locally from [uri].
     *
     * Returns null when no usable tags are found ("если они есть"). [fileName] (if known) is used
     * only as a title fallback when a title tag is absent; it is never used to invent an artist.
     */
    suspend fun requestByMp3Tags(
        context: Context,
        uri: Uri,
        fileName: String? = displayName(context, uri),
        trackTypes: Set<EnrichmentType> = EnrichmentRequest.DEFAULT_TRACK_TYPES,
        artistTypes: Set<EnrichmentType> = EnrichmentRequest.DEFAULT_ARTIST_TYPES,
        forceRefresh: Boolean = false,
    ): MusicMetaLookup? = withContext(Dispatchers.IO) {
        val tags = readAudioFileTags(context, uri) ?: run {
            Log.d(TAG, "requestByMp3Tags -> service: uri=$uri fileName='$fileName' no usable mp3 tags read -> null (will fall back to file name)")
            return@withContext null
        }
        Log.d(TAG, "requestByMp3Tags read local tags: uri=$uri fileName='$fileName' tags=$tags")
        val query = queryFromTags(tags, fileName) ?: run {
            Log.d(TAG, "requestByMp3Tags -> service: nothing usable in tags -> null (will fall back to file name)")
            return@withContext null
        }
        Log.d(TAG, "requestByMp3Tags -> service: query=${query.summary()} forceRefresh=$forceRefresh")
        val result = enrich(query, trackTypes, artistTypes, forceRefresh)
        Log.d(TAG, "requestByMp3Tags <- service: ${result.summary()}")
        result
    }

    /**
     * Make BOTH requests for an audio file:
     *  1. by file name, and
     *  2. by MP3 tags if usable tags are present.
     */
    suspend fun requestForAudioFile(
        context: Context,
        uri: Uri,
        trackTypes: Set<EnrichmentType> = EnrichmentRequest.DEFAULT_TRACK_TYPES,
        artistTypes: Set<EnrichmentType> = EnrichmentRequest.DEFAULT_ARTIST_TYPES,
        forceRefresh: Boolean = false,
    ): MusicMetaFileResult = withContext(Dispatchers.IO) {
        val fileName = displayName(context, uri)
        val tags = readAudioFileTags(context, uri)

        val byFileName = if (!fileName.isNullOrBlank()) {
            enrich(queryFromFileName(fileName), trackTypes, artistTypes, forceRefresh)
        } else {
            MusicMetaLookup(
                query = MusicMetaQuery(
                    mode = QueryMode.BY_FILE_NAME,
                    title = null,
                    artist = null,
                    artistQueryName = null,
                    album = null,
                    durationMs = null,
                    sourceFileName = fileName,
                ),
                track = null,
                artist = null,
            )
        }

        val byTags = tags
            ?.let { queryFromTags(it, fileName) }
            ?.let { enrich(it, trackTypes, artistTypes, forceRefresh) }

        MusicMetaFileResult(
            fileName = fileName,
            tags = tags,
            byFileName = byFileName,
            byTags = byTags,
        )
    }

    /** Releases the underlying engine. Call at app teardown; never per-screen. */
    fun close() = engine.close()

    // ---------------- internals ----------------

    private suspend fun enrich(
        query: MusicMetaQuery,
        trackTypes: Set<EnrichmentType>,
        artistTypes: Set<EnrichmentType>,
        forceRefresh: Boolean,
    ): MusicMetaLookup {
        Log.d(TAG, "enrich -> service: query=${query.summary()} trackTypes=$trackTypes artistTypes=$artistTypes forceRefresh=$forceRefresh")
        val track = trackLookup(query, trackTypes, forceRefresh)
        val artistName = query.artistQueryName?.takeIf { it.isNotBlank() }
        val artist = if (artistName != null) {
            Log.d(TAG, "engine.artistProfile -> service: name='$artistName' types=$artistTypes forceRefresh=$forceRefresh")
            val profile = engine.artistProfile(name = artistName, types = artistTypes, forceRefresh = forceRefresh)
            Log.d(TAG, "engine.artistProfile <- service: name='$artistName' -> '${profile.name}' bio=${!profile.bio?.text.isNullOrBlank()} photo=${profile.photo?.url != null}")
            profile
        } else {
            Log.d(TAG, "engine.artistProfile skipped: no artistQueryName")
            null
        }
        val result = MusicMetaLookup(query = query, track = track, artist = artist)
        Log.d(TAG, "enrich <- service: ${result.summary()}")
        return result
    }

    private suspend fun trackLookup(
        query: MusicMetaQuery,
        types: Set<EnrichmentType>,
        forceRefresh: Boolean,
    ): TrackProfile? {
        // musicmeta track identity resolution requires BOTH title + artist; blank artist -> NotFound.
        val title = query.title?.takeIf { it.isNotBlank() }
        val artist = query.artist?.takeIf { it.isNotBlank() }
        if (title == null || artist == null) {
            Log.d(TAG, "engine.enrich(track) skipped: title/artist blank (title=$title artist=$artist) -> no track request")
            return null
        }
        val request = EnrichmentRequest.forTrack(
            title = title,
            artist = artist,
            album = query.album?.takeIf { it.isNotBlank() },
            durationMs = query.durationMs,
        )
        Log.d(TAG, "engine.enrich(track) -> service: title='$title' artist='$artist' album='${query.album}' durationMs=${query.durationMs} types=$types forceRefresh=$forceRefresh")
        val results = engine.enrich(request, types, forceRefresh)
        Log.d(TAG, "engine.enrich(track) <- service: results=$results")
        return TrackProfile(title = title, artist = artist, results = results).also { Log.d(TAG, "trackLookup <- service: ${it.summary()}") }
    }

    private fun queryFromFileName(fileName: String): MusicMetaQuery {
        val cleaned = cleanBaseName(fileName)
        // Split "Artist - Title" BEFORE stripping separators; then sanitize each part
        // (remove dashes/other separators, collapse whitespace). A dash can't be both
        // an artist/title separator and removed first.
        val parts = cleaned.split(ARTIST_TITLE_SEPARATOR, limit = 2)
        val (artist, title) = if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            sanitizeSeparators(parts[0]) to sanitizeSeparators(parts[1])
        } else {
            null to sanitizeSeparators(cleaned)
        }
        return MusicMetaQuery(
            mode = QueryMode.BY_FILE_NAME,
            title = title.takeIf { it.isNotBlank() },
            artist = artist?.takeIf { it.isNotBlank() },
            // no "Artist - Title" split -> still let the author query run on the bare name,
            // but do NOT pretend it's an artist for track identity.
            artistQueryName = (artist?.takeIf { it.isNotBlank() }) ?: title.takeIf { it.isNotBlank() },
            album = null,
            durationMs = null,
            sourceFileName = fileName,
        )
    }

    private fun queryFromTags(tags: AudioFileTags, fileName: String?): MusicMetaQuery? {
        val artist = tags.artist?.takeIf { it.isNotBlank() } ?: tags.albumArtist?.takeIf { it.isNotBlank() }
        val titleTag = tags.title?.takeIf { it.isNotBlank() }
        val album = tags.album?.takeIf { it.isNotBlank() }

        // No title tag: fall back to file name ONLY if we still have an artist/album signal.
        val title = titleTag ?: if (artist != null || album != null) fileName?.let { cleanBaseName(it) } else null

        // Nothing usable -> no tag request (don't invent data).
        if (titleTag == null && artist == null && album == null) return null

        return MusicMetaQuery(
            mode = QueryMode.BY_TAGS,
            title = title?.takeIf { it.isNotBlank() },
            artist = artist,
            artistQueryName = artist,
            album = album,
            durationMs = tags.durationMs,
            sourceFileName = fileName,
        )
    }

    // ---------------- logging helpers ----------------

    private fun MusicMetaQuery.summary(): String =
        "mode=$mode title=${title?.let { "'$it'" }} artist=${artist?.let { "'$it'" }} " +
            "artistQueryName=${artistQueryName?.let { "'$it'" }} album=${album?.let { "'$it'" }} " +
            "durationMs=$durationMs sourceFileName=${sourceFileName?.let { "'$it'" }}"

    private fun MusicMetaLookup.summary(): String =
        "query={${query.summary()}} track=${track.summary()} artist=${artist?.name?.let { "'$it'" } ?: "null"}"

    private fun TrackProfile?.summary(): String {
        if (this == null) return "null"
        val lp = lyrics?.plainLyrics
        val ls = lyrics?.syncedLyrics
        return "TrackProfile(title='$title' artist='$artist' " +
            "lyricsPlain=${!lp.isNullOrBlank()}(${lp?.length ?: 0}ch) " +
            "lyricsSynced=${!ls.isNullOrBlank()}(${ls?.length ?: 0}ch) " +
            "instrumental=${lyrics?.isInstrumental} canonical=${runCatching { canonicalStatus.name }.getOrNull()})"
    }

    companion object {
        private const val TAG = "MusicMeta"

        /**
         * @param contact a URL or email MusicBrainz/Wikimedia can reach you at (required by those
         *   providers; folded into the User-Agent). No parentheses / line breaks. No API key needed
         *   for the keyless providers. `.contact()` must precede `.withDefaultProviders()`.
         */
        fun create(contact: String): MusicMetaEnricher {
            require(contact.isNotBlank()) { "contact must not be blank" }
            val engine = EnrichmentEngine.Builder()
                .contact(contact.trim())
                .withDefaultProviders()
                .build()
            return MusicMetaEnricher(engine)
        }

        // ---------- MP3/audio tag reading (Android, local; no network) ----------

        /** Reads available audio tags. Returns null when nothing readable / no tag present. */
        fun readAudioFileTags(context: Context, uri: Uri): AudioFileTags? {
            val retriever = MediaMetadataRetriever()
            return try {
                setDataSource(context, retriever, uri)
                val title = retriever.meta(MediaMetadataRetriever.METADATA_KEY_TITLE)
                val artist = retriever.meta(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                val albumArtist = retriever.meta(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                val album = retriever.meta(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                val composer = retriever.meta(MediaMetadataRetriever.METADATA_KEY_COMPOSER)
                val genre = retriever.meta(MediaMetadataRetriever.METADATA_KEY_GENRE)
                val durationMs = retriever.meta(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                val year = retriever.meta(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull()

                // "теги есть" = at least one real tag key; container duration alone is not a tag.
                val hasAny = listOfNotNull(title, artist, albumArtist, album, composer, genre).isNotEmpty() ||
                    year != null
                if (!hasAny) {
                    null
                } else {
                    AudioFileTags(
                        title = title,
                        artist = artist,
                        albumArtist = albumArtist,
                        album = album,
                        composer = composer,
                        genre = genre,
                        durationMs = durationMs,
                        year = year,
                    )
                }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        /** Best display/file name for a `content://`, `file://` or plain path [uri]. */
        fun displayName(context: Context, uri: Uri): String? {
            if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
                val fromResolver = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
                    }
                }.getOrNull()
                if (!fromResolver.isNullOrBlank()) return fromResolver
            }
            val last = uri.lastPathSegment ?: uri.path ?: return null
            return last.substringAfterLast('/').substringAfterLast('\\').takeIf { it.isNotBlank() }
        }

        // ---------- filename parsing helpers ----------

        // "Artist - Title", "Artist- Title", "Artist -Title", "Artist-Title" (dash needs no surrounding spaces)
        private val ARTIST_TITLE_SEPARATOR = Regex("\\s*[-–—]\\s*")
        private val LEADING_TRACK_NUMBER = Regex("^\\s*\\d{1,3}(?!\\d)(?:\\s*[.\\-_)]\\s*|\\s+|$)")

        /** Strip extension, `_`->` `, surrounding noise and a leading track number. */
        private fun cleanBaseName(fileName: String): String {
            val noPath = fileName.substringAfterLast('/').substringAfterLast('\\')
            val noExt = noPath.substringBeforeLast('.', noPath).ifBlank { noPath }
            val noTrackNo = noExt.replace('_', ' ').trim().replace(LEADING_TRACK_NUMBER, "").trim()
            return noTrackNo.ifBlank { noExt.trim() }
        }

        /** Strip extension/etc. stays in [cleanBaseName]; here remove dashes + other separators -> spaces, collapse whitespace. */
        private val SEPARATORS = Regex("[\\p{P}\\p{S}]+")
        private val WHITESPACE = Regex("\\s+")

        /** Remove ALL dashes and other separators/punctuation; replace with spaces; collapse + trim. */
        private fun sanitizeSeparators(s: String): String =
            s.replace(SEPARATORS, " ").replace(WHITESPACE, " ").trim()

        // ---------- MediaMetadataRetriever plumbing ----------

        private fun setDataSource(context: Context, retriever: MediaMetadataRetriever, uri: Uri) {
            when (uri.scheme) {
                ContentResolver.SCHEME_CONTENT, ContentResolver.SCHEME_ANDROID_RESOURCE ->
                    retriever.setDataSource(context, uri)

                ContentResolver.SCHEME_FILE -> {
                    val path = uri.path
                    if (path != null) retriever.setDataSource(path) else retriever.setDataSource(context, uri)
                }

                null, "" -> retriever.setDataSource(uri.toString())

                else -> {
                    // plain filesystem path or unknown scheme
                    val asPath = uri.toString()
                    retriever.setDataSource(asPath)
                }
            }
        }

        private fun MediaMetadataRetriever.meta(key: Int): String? =
            runCatching { extractMetadata(key) }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}
