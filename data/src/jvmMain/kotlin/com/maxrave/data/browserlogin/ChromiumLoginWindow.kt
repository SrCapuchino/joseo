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

package com.maxrave.data.browserlogin

import com.maxrave.common.Config
import com.maxrave.domain.repository.BrowserCookies
import com.maxrave.domain.repository.BrowserLoginTarget
import com.maxrave.domain.repository.GoogleLoginWindow
import com.maxrave.logger.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.delay
import kotlinx.coroutines.future.await
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.util.Locale
import java.util.concurrent.CompletionStage
import java.util.concurrent.TimeUnit

/**
 * Opens the Chrome or Edge already installed with an empty profile of its own, and asks that window,
 * through the browser's own DevTools connection on this computer, for YouTube's cookies once the user is
 * in. The user's everyday browser is never touched. The window is closed and its profile deleted at the
 * end, whatever happened, so the session is kept in one place only.
 */
internal class ChromiumLoginWindow(
    private val folder: File,
    /** Google's page in the language of this computer. */
    private val url: String = Config.LOG_IN_URL.replace("&hl=en", "&hl=${Locale.getDefault().language}"),
    private val extraArguments: List<String> = emptyList(),
    private val browsers: List<File> = installedBrowsers(),
    private val isSignedIn: (List<BrowserCookieRecord>) -> Boolean = ::signedIn,
) : GoogleLoginWindow {
    override suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) { browsers.any { it.isFile } }

    override suspend fun signIn(): BrowserCookies? =
        withContext(Dispatchers.IO) { cookies()?.let { BrowserCookieRecord.toCookies(it, BrowserLoginTarget.YOUTUBE) } }

    internal suspend fun cookies(): List<BrowserCookieRecord>? {
        val browser = browsers.first { it.isFile }
        deleteProfile()
        folder.mkdirs()
        val process =
            ProcessBuilder(
                listOf(
                    browser.path,
                    "--user-data-dir=${folder.absolutePath}",
                    "--remote-debugging-port=0",
                    "--no-first-run",
                    "--no-default-browser-check",
                    "--new-window",
                ) + extraArguments + url,
            ).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        var tools: DevTools? = null
        try {
            tools = DevTools.connect(address())
            Logger.i(TAG, "Window open with ${browser.name}")
            var missingLoginInfo = 0
            while (true) {
                delay(POLL_MS)
                val records = tools.cookies() ?: return null
                if (isSignedIn(records)) {
                    // YouTube's own cookie comes a moment after Google's; without it, wait a little, not forever.
                    if (records.any { it.name == "LOGIN_INFO" } || ++missingLoginInfo > LOGIN_INFO_POLLS) return records
                }
                if (!tools.hasPage()) return null
            }
        } catch (_: ClosedReceiveChannelException) {
            return null
        } finally {
            withContext(NonCancellable) {
                runCatching { withTimeoutOrNull(3_000) { tools?.close() } }
                runInterruptible { if (!process.waitFor(5, TimeUnit.SECONDS)) process.destroy() }
                deleteProfile()
            }
        }
    }

    /** The browser writes its port and address there once it listens. */
    private suspend fun address(): URI =
        withTimeout(30_000) {
            val file = File(folder, "DevToolsActivePort")
            while (true) {
                val lines = runCatching { file.readLines() }.getOrDefault(emptyList())
                if (lines.size >= 2) return@withTimeout URI("ws://127.0.0.1:${lines[0].trim()}${lines[1].trim()}")
                delay(200)
            }
            error("unreachable")
        }

    /** The browser lets go of its files a moment after it closes. */
    private suspend fun deleteProfile() {
        repeat(20) {
            if (!folder.exists() || folder.deleteRecursively()) return
            delay(250)
        }
        Logger.w(TAG, "The window's profile could not be deleted")
    }

    companion object {
        private const val TAG = "LoginWindow"
        private const val POLL_MS = 1_200L
        private const val LOGIN_INFO_POLLS = 8

        private fun signedIn(records: List<BrowserCookieRecord>): Boolean {
            val now = System.currentTimeMillis() / 1_000
            val names =
                records
                    .filter { it.matchesMusicHost() && it.path == "/" && it.isCurrent(now) && it.value.isNotEmpty() }
                    .mapTo(HashSet()) { it.name }
            return "SID" in names && ("SAPISID" in names || "__Secure-3PAPISID" in names)
        }

        private fun installedBrowsers(): List<File> {
            val roots = listOf("ProgramFiles", "ProgramFiles(x86)", "LOCALAPPDATA").mapNotNull { System.getenv(it) }
            return listOf(
                "Google/Chrome/Application/chrome.exe",
                "Microsoft/Edge/Application/msedge.exe",
                "BraveSoftware/Brave-Browser/Application/brave.exe",
            ).flatMap { path -> roots.map { File(it, path) } }
        }
    }
}

/** The few things asked of the window, over the browser's DevTools protocol. */
internal class DevTools private constructor(
    private val socket: WebSocket,
    private val messages: Channel<String>,
) {
    private var lastId = 0

    /** Null when the browser is gone. */
    suspend fun cookies(): List<BrowserCookieRecord>? = ask("Storage.getCookies")?.get("cookies")?.jsonArray?.let(::parseCookies)

    suspend fun hasPage(): Boolean =
        ask("Target.getTargets")?.get("targetInfos")?.jsonArray.orEmpty().any {
            it.jsonObject["type"]?.jsonPrimitive?.contentOrNull == "page"
        }

    suspend fun close() {
        ask("Browser.close")
        socket.abort()
    }

    private suspend fun ask(method: String): JsonObject? {
        val id = ++lastId
        if (socket.isOutputClosed) return null
        socket.sendText("""{"id":$id,"method":"$method"}""", true).await()
        while (true) {
            val answer = Json.parseToJsonElement(messages.receive()).jsonObject
            if (answer["id"]?.jsonPrimitive?.intOrNull == id) return answer["result"]?.jsonObject
        }
    }

    companion object {
        suspend fun connect(address: URI): DevTools {
            val messages = Channel<String>(Channel.UNLIMITED)
            val listener =
                object : WebSocket.Listener {
                    private val text = StringBuilder()

                    override fun onText(
                        webSocket: WebSocket,
                        data: CharSequence,
                        last: Boolean,
                    ): CompletionStage<*>? {
                        text.append(data)
                        if (last) {
                            messages.trySend(text.toString())
                            text.setLength(0)
                        }
                        webSocket.request(1)
                        return null
                    }

                    override fun onClose(
                        webSocket: WebSocket,
                        statusCode: Int,
                        reason: String?,
                    ): CompletionStage<*>? {
                        messages.close()
                        return null
                    }

                    override fun onError(
                        webSocket: WebSocket,
                        error: Throwable?,
                    ) {
                        messages.close()
                    }
                }
            return DevTools(HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(address, listener).await(), messages)
        }

        fun parseCookies(cookies: JsonArray): List<BrowserCookieRecord> =
            cookies.mapNotNull { element ->
                val cookie = element.jsonObject
                fun text(key: String) = cookie[key]?.jsonPrimitive?.contentOrNull
                val host = text("domain") ?: return@mapNotNull null
                if (!BrowserCookieRecord.isYouTubeHost(host)) return@mapNotNull null
                BrowserCookieRecord(
                    host = host,
                    name = text("name") ?: return@mapNotNull null,
                    value = text("value").orEmpty(),
                    path = text("path") ?: "/",
                    // -1 for a cookie that lasts as long as the browser.
                    expiresSeconds = cookie["expires"]?.jsonPrimitive?.doubleOrNull?.toLong()?.coerceAtLeast(0) ?: 0,
                    secure = cookie["secure"]?.jsonPrimitive?.booleanOrNull == true,
                    httpOnly = cookie["httpOnly"]?.jsonPrimitive?.booleanOrNull == true,
                )
            }
    }
}
