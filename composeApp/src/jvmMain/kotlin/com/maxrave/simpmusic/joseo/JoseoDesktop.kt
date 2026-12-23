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

// Added for Joseo

package com.maxrave.simpmusic.joseo

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import com.maxrave.logger.Logger
import com.maxrave.simpmusic.appupdate.AppUpdater
import com.maxrave.simpmusic.escritorio.DesktopPlayerPage
import com.maxrave.simpmusic.escritorio.Teclado
import com.maxrave.simpmusic.playlistimport.PlaylistImporter
import com.maxrave.simpmusic.viewModel.UIEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.dsl.module
import java.io.File
import java.net.URI

/** What tells the desktop app apart from SimpMusic's, which it may share a computer with. */
object JoseoDesktop {
    const val ID = "com.musiquita.player"

    /** The minute this installer was made, as on the phone. Zero outside an installed copy. */
    val build: Long = System.getProperty("joseo.build")?.toLongOrNull() ?: 0L

    /** The installed program, set by its launcher. Null when run from Gradle. */
    private val program: String? = System.getProperty("jpackage.app-path")

    val module =
        module {
            if (program != null && build > 0 && System.getProperty("os.name").orEmpty().startsWith("Windows")) {
                single<AppUpdater> { WindowsAppUpdater(build, program) }
            }
        }

    /**
     * Opening Joseo while it waits by the clock only shows its window, so after an installer run by hand
     * the old copy kept coming back. When the one on disk is newer, this one gives way to it.
     */
    suspend fun giveWayToNewerCopy() =
        withContext(Dispatchers.IO) {
            if (program == null || build <= 0) return@withContext
            val onDisk = installedBuild(program)
            if (onDisk <= build) return@withContext
            Logger.i("AppUpdate", "Running $build, installed $onDisk: opening the installed one")
            runCatching { quitAndOpenAgain(program, installer = null) }
                .onFailure { Logger.w("AppUpdate", "Cannot open the installed copy: ${it::class.simpleName}") }
        }

    /** A double click on a playlist file, written as a link so it takes the same way as one. */
    fun fileLink(args: Array<String>): String? =
        args.map { it.trim('"') }.firstOrNull { it.endsWith(EXTENSION, ignoreCase = true) && File(it).isFile }?.let { File(it).toURI().toString() }

    /** Opens [link] when it is a playlist file; false for any other link. */
    fun open(
        link: String,
        importer: PlaylistImporter,
    ): Boolean {
        if (!link.startsWith("file:") || !link.endsWith(EXTENSION, ignoreCase = true)) return false
        importer.openFile {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(URI(link))
                    // Nobody's playlist is this long: some other file.
                    if (file.length() > MAX_FILE_BYTES) "" else file.readText()
                }.onFailure { Logger.w("JoseoDesktop", "Cannot read the playlist file: ${it::class.simpleName}") }.getOrDefault("")
            }
        }
        return true
    }

    private var spaceUnused = false

    /**
     * The keys no page took: space plays and pauses, Ctrl with an arrow changes song, Ctrl+F searches.
     * A text field lets the press of a space through and takes only the character that follows, while a
     * button does the opposite, so the space counts when neither was used.
     */
    /** The smallest window the computer's layout fits in, with its sidebar and its player bar. */
    val smallestWindow = java.awt.Dimension(980, 620)

    fun shortcut(
        event: KeyEvent,
        send: (UIEvent) -> Unit,
    ): Boolean {
        if (event.type == KeyEventType.KeyDown) {
            spaceUnused = event.key == Key.Spacebar && !event.isCtrlPressed && !event.isAltPressed
            if (event.key == Key.Escape) return DesktopPlayerPage.onEscape?.invoke() != null
            if (!event.isCtrlPressed) return false
            when (event.key) {
                Key.DirectionRight -> send(UIEvent.Next)
                Key.DirectionLeft -> send(UIEvent.Previous)
                Key.F -> Teclado.search.tryEmit(Unit)
                else -> return false
            }
            return true
        }
        if (!spaceUnused || event.utf16CodePoint != ' '.code || event.type != KeyEventType.Unknown) return false
        spaceUnused = false
        send(UIEvent.PlayPause)
        return true
    }

    private const val EXTENSION = ".joseo"
    private const val MAX_FILE_BYTES = 20L * 1024 * 1024
}
