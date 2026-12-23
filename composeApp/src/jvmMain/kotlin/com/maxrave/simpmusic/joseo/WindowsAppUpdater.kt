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

import com.maxrave.data.io.getHomeFolderPath
import com.maxrave.ktorext.getEngine
import com.maxrave.logger.Logger
import com.maxrave.simpmusic.appupdate.AppRelease
import com.maxrave.simpmusic.appupdate.AppUpdater
import com.maxrave.simpmusic.appupdate.JOSEO_REPOSITORY
import com.maxrave.simpmusic.appupdate.UpdateStep
import com.maxrave.simpmusic.appupdate.newerRelease
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.hours

private const val TAG = "AppUpdate"

/**
 * The phone's updater, for the installed Windows app: the same releases, their `.msi` instead of their
 * APK. The checksum GitHub publishes vouches for the file, since the installer carries no signature.
 */
internal class WindowsAppUpdater(
    private val installed: Long,
    private val program: String,
) : AppUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client by lazy { HttpClient(getEngine()) }
    private var job: Job? = null
    private var checkedThisRun = false

    /** The newest build the user put off, not offered again until the next launch. */
    private var putOff = 0L

    private val _step = MutableStateFlow<UpdateStep>(UpdateStep.Idle)
    override val step: StateFlow<UpdateStep> = _step.asStateFlow()

    override fun check(byHand: Boolean) {
        if (!byHand && checkedThisRun) return
        if (!checkedThisRun) {
            checkedThisRun = true
            // Closing the window leaves Joseo by the clock, so one run can last for days.
            scope.launch {
                while (true) {
                    delay(LOOK_AGAIN_AFTER)
                    val now = _step.value
                    if (now is UpdateStep.Idle || now is UpdateStep.UpToDate || (now is UpdateStep.Failed && now.release == null)) look(byHand = false)
                }
            }
        }
        look(byHand)
    }

    private fun look(byHand: Boolean) {
        if (job?.isActive == true) return
        job =
            scope.launch {
                if (byHand) _step.value = UpdateStep.Checking
                try {
                    val response =
                        client.get("https://api.github.com/repos/$JOSEO_REPOSITORY/releases/latest") {
                            header(HttpHeaders.Accept, "application/vnd.github+json")
                            header(HttpHeaders.UserAgent, "Joseo")
                        }
                    if (!response.status.isSuccess() && response.status != HttpStatusCode.NotFound) throw IOException("HTTP ${response.status.value}")
                    val release = newerRelease(response.bodyAsText(), installed, ".msi")
                    Logger.i(TAG, "Installed $installed, newer release: ${release?.build}")
                    when {
                        release == null -> {
                            folder.deleteRecursively()
                            _step.value = if (byHand) UpdateStep.UpToDate else UpdateStep.Idle
                        }
                        !byHand && release.build <= putOff -> _step.value = UpdateStep.Idle
                        // Installed by hand while this copy was open: opening it again is all that is left.
                        installedBuild(program) >= release.build -> _step.value = UpdateStep.Ready(release)
                        installerOf(release).isIntact(release) -> _step.value = UpdateStep.Ready(release)
                        // Fetched quietly, so the only thing left to ask is whether to install it.
                        else -> fetch(release, quiet = !byHand)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(TAG, "Cannot check for updates: ${e::class.simpleName} ${e.message}")
                    _step.value = if (byHand) UpdateStep.Failed(null) else UpdateStep.Idle
                }
            }
    }

    override fun download(release: AppRelease) {
        job?.cancel()
        job = scope.launch { fetch(release, quiet = false) }
    }

    override fun dismiss() {
        job?.cancel()
        when (val now = _step.value) {
            is UpdateStep.Ready -> putOff = now.release.build
            is UpdateStep.Failed -> putOff = now.release?.build ?: putOff
            else -> Unit
        }
        _step.value = UpdateStep.Idle
    }

    private suspend fun fetch(
        release: AppRelease,
        quiet: Boolean,
    ) {
        try {
            if (!quiet) _step.value = UpdateStep.Downloading(release, 0f)
            folder.deleteRecursively()
            folder.mkdirs()
            val target = installerOf(release)
            client.prepareGet(release.url) { header(HttpHeaders.UserAgent, "Joseo") }.execute { response ->
                if (!response.status.isSuccess()) throw IOException("HTTP ${response.status.value}")
                val body = response.bodyAsChannel()
                val buffer = ByteArray(64 * 1024)
                var written = 0L
                target.outputStream().use { file ->
                    while (true) {
                        val read = body.readAvailable(buffer, 0, buffer.size)
                        if (read < 0) break
                        file.write(buffer, 0, read)
                        written += read
                        if (written > release.size) throw IOException("Longer than announced")
                        if (!quiet) _step.value = UpdateStep.Downloading(release, (written * 100 / release.size) / 100f)
                    }
                }
            }
            if (!target.isIntact(release)) throw IOException("Checksum does not match")
            Logger.i(TAG, "Downloaded build ${release.build}")
            _step.value = UpdateStep.Ready(release)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "Download failed: ${e::class.simpleName} ${e.message}")
            folder.deleteRecursively()
            _step.value = if (quiet) UpdateStep.Idle else UpdateStep.Failed(release)
        }
    }

    /** Windows cannot replace a program that is running: a script waits for this one to close, and opens it again. */
    override fun install(release: AppRelease) {
        if (_step.value is UpdateStep.Installing) return
        _step.value = UpdateStep.Installing(release)
        job =
            scope.launch {
                try {
                    val installer = installerOf(release)
                    if (installedBuild(program) >= release.build) {
                        quitAndOpenAgain(program, installer = null)
                    } else {
                        if (!installer.isIntact(release)) throw IOException("The download is gone or changed")
                        quitAndOpenAgain(program, installer.name)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.e(TAG, "Cannot install: ${e::class.simpleName} ${e.message}")
                    _step.value = UpdateStep.Failed(release)
                }
            }
    }

    private fun installerOf(release: AppRelease) = File(folder, "joseo-${release.build}.msi")
}

private val LOOK_AGAIN_AFTER = 3.hours

private val folder by lazy { File(getHomeFolderPath(listOf(".simpmusic", "update"))) }

/**
 * The build now on disk, read from the launcher's own settings. An installer run while Joseo is open
 * replaces the files and leaves the old copy running. Zero when it cannot be read.
 */
internal fun installedBuild(program: String): Long =
    runCatching {
        val launcher = File(program)
        val settings = File(launcher.absoluteFile.parentFile, "app/${launcher.nameWithoutExtension}.cfg").readText()
        Regex("""-Djoseo\.build=(\d+)""").find(settings)?.groupValues?.get(1)?.toLong()
    }.getOrNull() ?: 0L

/** Leaves a script waiting for this copy to close: it installs [installer], if any, and opens Joseo again. */
internal fun quitAndOpenAgain(
    program: String,
    installer: String?,
) {
    folder.mkdirs()
    val script = File(folder, "update.cmd").apply { writeText(updateScript(installer)) }
    // ".\\" because Windows can be told not to look for programs in the current folder.
    ProcessBuilder("cmd.exe", "/c", ".\\${script.name}")
        .directory(folder)
        // Passed aside: a script is read in the console's own alphabet, which breaks names like "Íñigo".
        .apply { environment()["JOSEO_PROGRAM"] = program }
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
    exitProcess(0)
}

/** `ping` is the pause that works without a console window; `/passive` shows a progress bar and asks nothing. */
internal fun updateScript(installer: String?): String =
    listOfNotNull(
        "@echo off",
        "ping -n 4 127.0.0.1 >nul",
        installer?.let { "start \"\" /wait msiexec.exe /i \"$it\" /passive /norestart" },
        "start \"\" \"%JOSEO_PROGRAM%\"",
    ).joinToString("\r\n", postfix = "\r\n")

private fun File.isIntact(release: AppRelease): Boolean {
    if (!isFile || length() != release.size) return false
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) } == release.sha256
}
