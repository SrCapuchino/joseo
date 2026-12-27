/*
 * SimpMusic - https://github.com/maxrave-dev/SimpMusic
 * Copyright (C) 2023-present maxrave-dev and contributors
 *
 * Licensed under the GNU General Public License v3.0 with additional terms
 * under section 7 (see the LICENSE file). In short:
 * - Do not use this code in closed-source or non-GPL software. Any software
 *   that includes it and is distributed must be released, with its full
 *   source code, under the GPL v3.
 * - Keep this notice intact and show "Based on SimpMusic by maxrave-dev"
 *   in the app's About or Credits screen.
 * - Give modified versions a different name, application ID and icon, and do
 *   not use the SimpMusic name or logo.
 * - Do not use this code to train, fine-tune or evaluate AI models.
 *
 * Violations will be reported, including DMCA takedown notices to the
 * hosting service or app store.
 */

package com.maxrave.data.librarysync

import com.maxrave.data.db.SyncDao
import com.maxrave.logger.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import kotlin.io.encoding.Base64

// Added for Joseo.

/** A playlist's own picture: the file's name, which is its content's hash, and its bytes in Base64. */
@Serializable
internal data class CoverWire(
    val name: String,
    val data: String,
)

/**
 * The pictures the user picked for local playlists. The database keeps the path of a file on this device,
 * which means nothing on the other one: only the name travels with the playlist, and each side asks for the
 * pictures it is missing. That also mends the playlists that were sent with the other device's path.
 */
internal class SyncCovers(
    private val dao: SyncDao,
    private val directory: Path,
    private val files: FileSystem,
) {
    /** The cover as it travels: a link as it is, and a picture of this device by its name. */
    fun outgoing(thumbnail: String?): String? = if (isFile(thumbnail)) nameOf(thumbnail)?.let { PREFIX + it } else thumbnail

    /** The cover as this device keeps it. The picture itself may still be on its way. */
    fun incoming(
        thumbnail: String?,
        existing: String?,
    ): String? {
        if (!isFile(thumbnail)) return thumbnail
        val name = nameOf(thumbnail) ?: return existing
        return if (name == nameOf(existing) && isHere(existing)) existing else urlOf(name)
    }

    /** The pictures playlists point at that are not on this device, after pointing them at the ones that are. */
    suspend fun missing(): List<String> =
        dao
            .localPlaylists()
            .filter { isFile(it.thumbnail) && !isHere(it.thumbnail) }
            .mapNotNull { playlist ->
                val name = nameOf(playlist.thumbnail) ?: return@mapNotNull null
                if (!files.exists(directory / name)) return@mapNotNull name
                dao.setLocalPlaylistMeta(playlist.id, playlist.title, urlOf(name))
                null
            }.distinct()

    /** The pictures called [names] that this device has, as many as fit in one message. */
    suspend fun read(names: Collection<String>): List<CoverWire> {
        if (names.isEmpty()) return emptyList()
        val own = dao.localPlaylists().mapNotNull { it.thumbnail }.filter { isFile(it) && isHere(it) }.associate { nameOf(it) to pathOf(it) }
        var room = MAX_MESSAGE
        return names.filter { NAME.matches(it) }.distinct().mapNotNull { name ->
            try {
                val path = own[name] ?: (directory / name).takeIf { files.exists(it) } ?: return@mapNotNull null
                val size = files.metadata(path).size ?: return@mapNotNull null
                if (size > MAX_COVER || size > room) return@mapNotNull null
                room -= size
                CoverWire(name, Base64.encode(files.read(path) { readByteArray() }))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Logger.w(TAG, "cover $name not read: ${e.message}")
                null
            }
        }
    }

    suspend fun store(covers: List<CoverWire>) {
        if (covers.isEmpty()) return
        covers.forEach { cover ->
            try {
                // From outside: only a picture, only by a plain name, only into this folder.
                if (!NAME.matches(cover.name)) return@forEach
                val bytes = Base64.decode(cover.data)
                if (bytes.size > MAX_COVER || !isPicture(bytes)) return@forEach
                files.createDirectories(directory)
                val part = directory / "${cover.name}.part"
                files.write(part) { write(bytes) }
                files.atomicMove(part, directory / cover.name)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Logger.w(TAG, "cover ${cover.name} not saved: ${e.message}")
            }
        }
        missing()
    }

    /** Not a link: a file, here or on the other device, or a name an older version kept as it came. */
    private fun isFile(thumbnail: String?) = thumbnail != null && listOf("file:", "/", PREFIX).any(thumbnail::startsWith)

    private fun nameOf(thumbnail: String?): String? =
        thumbnail?.removePrefix(PREFIX)?.substringAfterLast('/')?.substringAfterLast('\\')?.takeIf { NAME.matches(it) }

    private fun isHere(thumbnail: String?): Boolean = thumbnail != null && runCatching { files.exists(pathOf(thumbnail)) }.getOrDefault(false)

    private fun pathOf(url: String): Path {
        val plain = decode(url.removePrefix("file:").replace(Regex("^/{2,}"), "/"))
        return (if (DRIVE.containsMatchIn(plain)) plain.drop(1) else plain).toPath()
    }

    /** Written the way `File.toURI()` does, since that is how the cover picker saves them. */
    private fun urlOf(name: String): String {
        val path = (directory / name).toString().replace('\\', '/')
        return "file:" + encode(if (path.startsWith("/")) path else "/$path")
    }

    private fun encode(path: String): String =
        buildString {
            path.encodeToByteArray().forEach { byte ->
                val char = (byte.toInt() and 0xff).toChar()
                if (char.code < 128 && (char.isLetterOrDigit() || char in "/:-._~!$&'()*+,;=@")) {
                    append(char)
                } else {
                    append('%').append(char.code.toString(16).uppercase().padStart(2, '0'))
                }
            }
        }

    private fun decode(path: String): String {
        if ('%' !in path) return path
        val out = mutableListOf<Byte>()
        var at = 0
        while (at < path.length) {
            val hex = if (path[at] == '%') path.substring(at + 1, minOf(at + 3, path.length)).toIntOrNull(16) else null
            if (hex != null) {
                out += hex.toByte()
                at += 3
            } else {
                out += path[at].toString().encodeToByteArray().toList()
                at++
            }
        }
        return out.toByteArray().decodeToString()
    }

    private fun isPicture(bytes: ByteArray): Boolean {
        fun starts(vararg head: Int) = bytes.size > head.size && head.indices.all { (bytes[it].toInt() and 0xff) == head[it] }
        return starts(0xff, 0xd8, 0xff) || starts(0x89, 0x50, 0x4e, 0x47) || starts(0x52, 0x49, 0x46, 0x46)
    }

    private companion object {
        const val TAG = "LibrarySync"
        const val PREFIX = "joseo-cover:"
        val NAME = Regex("[A-Za-z0-9_-]{1,80}\\.(jpg|jpeg|png|webp)")
        val DRIVE = Regex("^/[A-Za-z]:")
        const val MAX_COVER = 2L * 1024 * 1024
        const val MAX_MESSAGE = 3L * 1024 * 1024
    }
}
