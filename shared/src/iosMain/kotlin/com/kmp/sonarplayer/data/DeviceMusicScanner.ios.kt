package com.kmp.sonarplayer.data

import com.kmp.sonarplayer.domain.model.Track
import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSDownloadsDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSMusicDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringByAppendingPathComponent

/** Extra folders added at runtime (e.g. via a document picker on iOS). */
object IosMusicFolders {
    val folders = mutableSetOf<String>()
    fun addFolder(path: String) { folders += path }
    fun removeFolder(path: String) { folders -= path }
}

@OptIn(ExperimentalForeignApi::class)
actual class DeviceMusicScanner actual constructor() {

    private val audioExtensions = setOf("mp3", "m4a", "wav", "aac", "flac", "aiff", "aif", "caf", "ogg", "opus")

    actual suspend fun scanAudio(): List<Track> = withContext(Dispatchers.Default) {
        val roots = mutableListOf<String>()
        roots += NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).map { it.toString() }
        roots += NSSearchPathForDirectoriesInDomains(NSMusicDirectory, NSUserDomainMask, true).map { it.toString() }
        roots += NSSearchPathForDirectoriesInDomains(NSDownloadsDirectory, NSUserDomainMask, true).map { it.toString() }
        roots += IosMusicFolders.folders

        val out = mutableListOf<Track>()
        roots.filter { it.isNotBlank() }.forEach { root -> scanDir(root, out) }
        out.distinctBy { it.uri }.sortedBy { it.title.lowercase() }
    }

    private fun scanDir(path: String, out: MutableList<Track>) {
        val fm = NSFileManager.defaultManager
        val names = (fm.contentsOfDirectoryAtPath(path, null) as? List<*>)?.mapNotNull { it as? String } ?: return
        for (name in names) {
            val full = (path as NSString).stringByAppendingPathComponent(name)
            val isDir = memScoped {
                val flag = alloc<BooleanVar>()
                flag.value = false
                val exists = fm.fileExistsAtPath(full, isDirectory = flag.ptr)
                exists && flag.value
            }
            if (isDir) {
                scanDir(full, out)
            } else {
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext in audioExtensions) {
                    val folder = path.substringAfterLast('/').ifBlank { "Other" }
                    out += Track(
                        id = full,
                        title = name.substringBeforeLast('.'),
                        artist = "Unknown artist",
                        uri = full,
                        folder = folder,
                        durationMs = 0L,
                    )
                }
            }
        }
    }
}
