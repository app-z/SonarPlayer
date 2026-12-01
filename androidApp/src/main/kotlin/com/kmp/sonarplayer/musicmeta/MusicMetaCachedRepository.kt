package com.kmp.sonarplayer.musicmeta

import android.content.Context
import android.net.Uri
import com.kmp.sonarplayer.data.musicmeta.MusicMetaEnricher
import com.kmp.sonarplayer.data.musicmeta.MusicMetaEnricher.AudioFileTags
import com.landofoz.musicmeta.ArtistProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Which request produced a cached record. */
enum class MusicMetaCacheSource { BY_TAGS, BY_FILE_NAME }

/** Cached song + author record returned by [MusicMetaCachedRepository]. */
data class CachedMusicMeta(
    val song: SongEntity,
    val artist: ArtistEntity?,
    /** true if served from Room cache without hitting `musicmeta`. */
    val fromCache: Boolean,
)

/**
 * Android-only repository:
 *  - request `musicmeta` **by MP3/audio tags** if usable tags exist, otherwise **by title / file name**;
 *  - **cache the result in Room** ([MusicMetaDatabase], songs + artists tables), keyed by the query;
 *  - return the cached record on subsequent identical requests (freshness [cacheTtlMs], `forceRefresh` to bypass).
 *
 * Nothing here touches commonMain/iOS. `musicmeta` is keyless for its keyless providers; `contact`
 * (URL/email for MusicBrainz/Wikimedia User-Agent) is required. See library docs re: attribution.
 */
class MusicMetaCachedRepository(
    private val db: MusicMetaDatabase,
    private val enricher: MusicMetaEnricher,
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
) {

    /**
     * Request `musicmeta` by tags or title and cache the result.
     *
     * @param context any context (app context is used).
     * @param uri optional audio file (`content://`, `file://`, path); tags are read locally.
     * @param title explicit song title OR file name; used when no usable tags / no [uri].
     * @param forceRefresh bypass Room cache (and `musicmeta`'s own cache) and re-fetch.
     */
    suspend fun lookupSongByTagsOrTitle(
        context: Context,
        uri: Uri? = null,
        title: String? = null,
        forceRefresh: Boolean = false,
    ): CachedMusicMeta? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext

        val fileName = uri?.let { MusicMetaEnricher.displayName(appContext, it) }?.takeIf { it.isNotBlank() }
        val tags = uri?.let { MusicMetaEnricher.readAudioFileTags(appContext, it) }

        val hasUsableTags = tags.hasUsableTags()
        val sourceName = fileName ?: title?.takeIf { it.isNotBlank() }

        val queryTitle = tags?.title?.takeIf { it.isNotBlank() }
            ?: sourceName?.takeIf { it.isNotBlank() }
        val queryArtist = tags?.artist?.takeIf { it.isNotBlank() }
            ?: tags?.albumArtist?.takeIf { it.isNotBlank() }
        val queryAlbum = tags?.album?.takeIf { it.isNotBlank() }

        val source = if (hasUsableTags) MusicMetaCacheSource.BY_TAGS else MusicMetaCacheSource.BY_FILE_NAME

        // Nothing to query on at all.
        if (queryTitle == null && queryArtist == null && queryAlbum == null && sourceName == null) {
            return@withContext null
        }

        val queryKey = songQueryKey(
            source = source,
            // filename mode keys on the raw name; tag mode keys on extracted fields
            title = if (source == MusicMetaCacheSource.BY_FILE_NAME) sourceName else queryTitle,
            artist = queryArtist,
            album = queryAlbum,
        )

        // ---- cache first ----
        if (!forceRefresh) {
            db.songDao().findByQueryKey(queryKey)?.let { cached ->
                if (isFresh(cached.fetchedAtMs)) {
                    val artist = cached.artistName?.let { db.artistDao().findByName(normalize(it)) }
                    return@withContext CachedMusicMeta(song = cached, artist = artist, fromCache = true)
                }
            }
        }

        // ---- request musicmeta: by tags if usable, else by title / file name ----
        val lookup = when (source) {
            MusicMetaCacheSource.BY_TAGS -> {
                val tagged = if (uri != null) {
                    enricher.requestByMp3Tags(
                        context = appContext,
                        uri = uri,
                        fileName = sourceName ?: queryTitle,
                        forceRefresh = forceRefresh,
                    )
                } else {
                    null
                }
                // fall back to a title request if tag-based request yields nothing
                tagged ?: enricher.requestByFileName(
                    sourceName ?: queryTitle ?: queryArtist ?: return@withContext null,
                    forceRefresh = forceRefresh,
                )
            }

            MusicMetaCacheSource.BY_FILE_NAME -> {
                val nameForTitle = sourceName ?: queryTitle ?: return@withContext null
                enricher.requestByFileName(nameForTitle, forceRefresh = forceRefresh)
            }
        }

        val track = lookup.track
        val artist = lookup.artist

        val artistName = track?.artist?.takeIf { it.isNotBlank() }
            ?: queryArtist
            ?: artist?.name?.takeIf { it.isNotBlank() }

        val songEntity = SongEntity(
            queryKey = queryKey,
            cacheSource = source.name,
            title = track?.title?.takeIf { it.isNotBlank() } ?: queryTitle,
            artist = artistName,
            album = queryAlbum,
            durationMs = track?.trackMetadata?.durationMs ?: tags?.durationMs,
            genres = track?.genres?.joinToString(", ") { it.name },
            lyricsPlain = track?.lyrics?.plainLyrics,
            lyricsSynced = track?.lyrics?.syncedLyrics,
            lyricsInstrumental = track?.lyrics?.isInstrumental,
            musicBrainzId = track?.identifiers?.musicBrainzId,
            isrc = track?.identifiers?.isrc,
            wikidataId = track?.identifiers?.wikidataId,
            canonicalStatus = track?.canonicalStatus?.name,
            artistName = artistName?.let { normalize(it) },
            fetchedAtMs = nowMs(),
        )

        val artistEntity = artist?.toEntity(fetchedAtMs = nowMs())

        // ---- cache result in Room ----
        db.songDao().upsert(songEntity)
        if (artistEntity != null) db.artistDao().upsert(artistEntity)

        CachedMusicMeta(song = songEntity, artist = artistEntity, fromCache = false)
    }

    /** Convenience: request by title/file name only (no file access). */
    suspend fun lookupSongByTitle(
        context: Context,
        title: String,
        forceRefresh: Boolean = false,
    ): CachedMusicMeta? = lookupSongByTagsOrTitle(context, uri = null, title = title, forceRefresh = forceRefresh)

    /** Read a cached song record by its cache key without hitting `musicmeta`. */
    suspend fun cachedSong(queryKey: String): SongEntity? = db.songDao().findByQueryKey(queryKey)

    /** Read a cached author record by (normalized) name without hitting `musicmeta`. */
    suspend fun cachedArtist(name: String): ArtistEntity? = db.artistDao().findByName(normalize(name))

    suspend fun clearCache() {
        db.songDao().clear()
        db.artistDao().clear()
    }

    fun close() {
        enricher.close()
        db.close()
    }

    // ---------- internals ----------

    private fun isFresh(fetchedAtMs: Long): Boolean =
        cacheTtlMs <= 0L || nowMs() - fetchedAtMs <= cacheTtlMs

    private fun AudioFileTags?.hasUsableTags(): Boolean =
        this != null &&
            (!title.isNullOrBlank() || !artist.isNullOrBlank() || !albumArtist.isNullOrBlank() || !album.isNullOrBlank())

    private fun ArtistProfile.toEntity(fetchedAtMs: Long): ArtistEntity = ArtistEntity(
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
        fetchedAtMs = fetchedAtMs,
    )

    companion object {
        const val DEFAULT_CACHE_TTL_MS: Long = 7L * 24 * 60 * 60 * 1000 // 7 days

        fun create(
            context: Context,
            contact: String,
            cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
            databaseName: String = MusicMetaDatabase.DATABASE_NAME,
        ): MusicMetaCachedRepository = MusicMetaCachedRepository(
            db = MusicMetaDatabase.create(context, databaseName),
            enricher = MusicMetaEnricher.create(contact),
            cacheTtlMs = cacheTtlMs,
        )

        /** Stable, case/space-insensitive cache key. */
        fun songQueryKey(
            source: MusicMetaCacheSource,
            title: String?,
            artist: String?,
            album: String?,
        ): String = buildString {
            append(source.name)
            append('|').append(normalize(title))
            append('|').append(normalize(artist))
            append('|').append(normalize(album))
        }

        fun normalize(s: String?): String =
            s?.trim()?.lowercase()?.replace(Regex("\\s+"), " ").orEmpty()

        private fun nowMs(): Long = System.currentTimeMillis()
    }
}
// end