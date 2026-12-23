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
package com.maxrave.simpmusic.appupdate

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import com.maxrave.ktorext.getEngine
import com.maxrave.logger.Logger
import com.maxrave.simpmusic.expect.isOnUnmeteredNetwork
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import java.io.File
import java.io.IOException
import java.security.MessageDigest

private const val TAG = "AppUpdate"

/** Added for Joseo. */
val appUpdateModule =
    module {
        single<AppUpdater> { GithubAppUpdater(androidContext()) }
    }

/**
 * Added for Joseo: looks at the repository's latest release, downloads its APK (by itself on Wi-Fi) and
 * hands it to Android. Two things vouch for the file: the checksum GitHub publishes, and Android itself,
 * which refuses an update signed with another key.
 */
internal class GithubAppUpdater(
    private val context: Context,
) : AppUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client by lazy { HttpClient(getEngine()) }
    private val folder = File(context.cacheDir, "app-update")
    private var job: Job? = null
    private var checkedThisRun = false

    private val _step = MutableStateFlow<UpdateStep>(UpdateStep.Idle)
    override val step: StateFlow<UpdateStep> = _step.asStateFlow()

    private val installed: Long
        get() = PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))

    override fun check(byHand: Boolean) {
        if (job?.isActive == true) return
        if (!byHand && (checkedThisRun || installed < FIRST_RELEASE_BUILD)) return
        checkedThisRun = true
        job =
            scope.launch {
                if (byHand) _step.value = UpdateStep.Checking
                try {
                    val response =
                        client.get("https://api.github.com/repos/$JOSEO_REPOSITORY/releases/latest") {
                            header(HttpHeaders.Accept, "application/vnd.github+json")
                            // GitHub turns away a request that names no client.
                            header(HttpHeaders.UserAgent, "Joseo")
                        }
                    // 404: nothing has been published yet.
                    if (!response.status.isSuccess() && response.status != HttpStatusCode.NotFound) throw IOException("HTTP ${response.status.value}")
                    val release = newerRelease(response.bodyAsText(), installed)
                    Logger.i(TAG, "Installed $installed, newer release: ${release?.build}")
                    when {
                        release == null -> {
                            folder.deleteRecursively()
                            _step.value = if (byHand) UpdateStep.UpToDate else UpdateStep.Idle
                        }
                        apkOf(release).isIntact(release) -> _step.value = UpdateStep.Ready(release)
                        // Fetched quietly, so the only thing left to ask is whether to install it.
                        isOnUnmeteredNetwork() && !byHand -> fetch(release, quiet = true)
                        else -> _step.value = UpdateStep.Available(release)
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
            val target = apkOf(release)
            client.prepareGet(release.url) { header(HttpHeaders.UserAgent, "Joseo") }.execute { response ->
                if (!response.status.isSuccess()) throw IOException("HTTP ${response.status.value}")
                val body = response.bodyAsChannel()
                val buffer = ByteArray(64 * 1024)
                var written = 0L
                var shown = 0
                target.outputStream().use { file ->
                    while (true) {
                        val read = body.readAvailable(buffer, 0, buffer.size)
                        if (read < 0) break
                        file.write(buffer, 0, read)
                        written += read
                        if (written > release.size) throw IOException("Longer than announced")
                        val percent = (written * 100 / release.size).toInt()
                        if (!quiet && percent != shown) {
                            shown = percent
                            _step.value = UpdateStep.Downloading(release, percent / 100f)
                        }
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

    override fun install(release: AppRelease) {
        if (_step.value is UpdateStep.Installing) return
        _step.value = UpdateStep.Installing(release)
        job =
            scope.launch {
                try {
                    val apk = apkOf(release)
                    if (!apk.isIntact(release)) throw IOException("The download is gone or changed")
                    commit(apk, release)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.e(TAG, "Cannot install: ${e::class.simpleName} ${e.message}")
                    _step.value = UpdateStep.Failed(release)
                }
            }
    }

    private fun commit(
        apk: File,
        release: AppRelease,
    ) {
        val installer = context.packageManager.packageInstaller
        val params =
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apk.length())
                // Granted from the second update on, once this app is the one that installed the last.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("joseo.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val action = "${context.packageName}.APP_UPDATE_$id"
            listen(action, release)
            val answer =
                PendingIntent.getBroadcast(
                    context,
                    id,
                    Intent(action).setPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        // Android writes the result into it.
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0,
                )
            session.commit(answer.intentSender)
        }
    }

    private fun listen(
        action: String,
        release: AppRelease,
    ) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                    if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                        // Android's own "update this app?" page, which also asks for the permission the first time.
                        val page = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                        // The dialog goes back to "ready", in case that page is closed without answering.
                        _step.value = UpdateStep.Ready(release)
                        if (page != null) context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        return
                    }
                    context.unregisterReceiver(this)
                    Logger.i(TAG, "Install status $status: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                    _step.value =
                        when (status) {
                            PackageInstaller.STATUS_SUCCESS -> UpdateStep.Idle
                            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateStep.Ready(release)
                            else -> UpdateStep.Failed(release)
                        }
                }
            }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private fun apkOf(release: AppRelease) = File(folder, "joseo-${release.build}.apk")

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
}
