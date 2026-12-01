package com.kmp.sonarplayer.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.kmp.sonarplayer.domain.model.Track
import com.kmp.sonarplayer.player.AndroidAudioContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

actual class DeviceMusicScanner actual constructor() {

    private val audioExtensions = setOf(
        "mp3", "m4a", "aac", "wav", "flac", "ogg", "oga", "opus", "3gp", "3gpp",
        "amr", "mid", "midi", "xmf", "mxmf", "rtttl", "rtx", "ota", "imy", "mpga", "aif", "aifc", "aiff",
        "wma", "m4b", "m4p", "mka", "ape", "wv", "tta", "dts", "ac3", "spx", "mka", "webm", "weba",
    )

    actual suspend fun scanAudio(): List<Track> = withContext(Dispatchers.IO) {
        val context = AndroidAudioContext.appContext

        // Ask the system media scanner to (re)index public audio dirs first.
        publicAudioRoots(context).forEach { root ->
            runCatching { MediaScannerConnection.scanFile(context, arrayOf(root.absolutePath), null, null) }
        }

        val mediaStoreTracks = queryMediaStore(context)
        val knownPaths = mediaStoreDataPaths(context).toMutableSet()

        // Merge raw filesystem results for anything MediaStore hasn't indexed.
        val fileTracks = publicAudioRoots(context).flatMap { scanDir(it, it.name.ifBlank { "Other" }) }
        val extraFileTracks = fileTracks.filter { track ->
            val path = track.uri.removePrefix("file://").substringBefore('?')
            knownPaths.add(path) // returns false if already present
        }

        (mediaStoreTracks + extraFileTracks)
            .distinctBy { it.uri }
            .sortedBy { it.title.lowercase() }
    }

    // ---------- MediaStore ----------

    private fun queryMediaStore(context: Context): List<Track> {
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Audio.Media.RELATIVE_PATH,
        )

        val tracks = mutableListOf<Track>()
        resolver.query(collection, projection, null, null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val bucketCol = cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            val relCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                val displayName = if (nameCol >= 0) cursor.getString(nameCol) else null
                val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) else null
                val title = rawTitle?.takeIf { it.isNotBlank() }
                    ?: displayName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                    ?: dataPath?.substringAfterLast('/')?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                    ?: "Unknown"
                val artist = (if (artistCol >= 0) cursor.getString(artistCol) else null)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown artist"
                val album = if (albumCol >= 0) cursor.getString(albumCol)?.takeIf { it.isNotBlank() } else null
                val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                val relative = if (relCol >= 0) cursor.getString(relCol) else null
                val folder = bucket?.takeIf { it.isNotBlank() }
                    ?: relative?.trim('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                    ?: dataPath?.substringBeforeLast('/', "")?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                    ?: "Other"
                val uri = ContentUris.withAppendedId(collection, id).toString()

                tracks += Track(
                    id = "ms-$id",
                    title = title,
                    artist = artist,
                    uri = uri,
                    folder = folder,
                    durationMs = duration.coerceAtLeast(0L),
                    album = album,
                )
            }
        }
        return tracks
    }

    private fun mediaStoreDataPaths(context: Context): Set<String> {
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val paths = mutableSetOf<String>()
        resolver.query(collection, arrayOf(MediaStore.Audio.Media.DATA), null, null, null)?.use { cursor ->
            val col = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            if (col >= 0) {
                while (cursor.moveToNext()) {
                    cursor.getString(col)?.let { paths += it }
                }
            }
        }
        return paths
    }

    // ---------- Raw filesystem fallback ----------

    private fun publicAudioRoots(context: Context): List<File> {
        val external = Environment.getExternalStorageDirectory()
        val roots = mutableListOf<File>()

        // Explicitly requested / common public audio folders.
        listOf(
            Environment.DIRECTORY_MUSIC,
            Environment.DIRECTORY_DOWNLOADS,
            Environment.DIRECTORY_PODCASTS,
            Environment.DIRECTORY_AUDIOBOOKS,
            Environment.DIRECTORY_RINGTONES,
            Environment.DIRECTORY_NOTIFICATIONS,
            Environment.DIRECTORY_ALARMS,
            "DCIM", "Movies", "Android/media",
        ).forEach { name ->
            runCatching {
                val dir = File(external, name)
                if (dir.exists()) roots += dir
            }
        }
        // Whole external storage root (scanner filters by extension).
        runCatching { if (external.exists()) roots += external }

        // Secondary volumes (SD card, USB-OTG): scan mounted roots under /storage.
        runCatching {
            File("/storage").listFiles()?.forEach { vol ->
                if (vol.isDirectory && vol.name !in setOf("emulated", "self")) roots += vol
            }
        }
        // App-specific external dirs across all volumes.
        runCatching { context.externalMediaDirs.forEach { if (it.exists()) roots += it } }

        return roots.distinct()
    }

    private fun scanDir(dir: File, folderName: String, depth: Int = 0): List<Track> {
        if (depth > 12) return emptyList()
        val results = mutableListOf<Track>()
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return results
        for (file in children) {
            when {
                file.isDirectory -> {
                    // Skip Android app sandboxes & huge non-audio trees.
                    if (file.name == "Android" && file.parent == Environment.getExternalStorageDirectory().absolutePath && depth == 0) continue
                    results += scanDir(file, file.name.ifBlank { folderName }, depth + 1)
                }

                file.isFile && file.extension.lowercase() in audioExtensions -> {
                    val path = file.absolutePath
                    results += Track(
                        id = "file-$path",
                        title = file.nameWithoutExtension,
                        artist = "Unknown artist",
                        uri = Uri.fromFile(file).toString(),
                        folder = folderName,
                        durationMs = 0L,
                    )
                }
            }
        }
        return results
    }
}
