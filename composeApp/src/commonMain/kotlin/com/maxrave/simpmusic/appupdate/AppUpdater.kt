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

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

// Added for Joseo: the app updates itself from its own releases on GitHub.

const val JOSEO_REPOSITORY = "SrCapuchino/joseo"

/** Builds made by scripts/build-apk.sh carry the minute they were made as versionCode; any other is not a release. */
internal const val FIRST_RELEASE_BUILD = 1_000_000L

/** A release newer than this build. [sha256] is what GitHub says the APK is. */
data class AppRelease(
    val build: Long,
    val name: String,
    val notes: String,
    val url: String,
    val size: Long,
    val sha256: String,
)

sealed interface UpdateStep {
    data object Idle : UpdateStep

    data object Checking : UpdateStep

    /** Asked for by hand, and there is nothing newer. */
    data object UpToDate : UpdateStep

    data class Available(
        val release: AppRelease,
    ) : UpdateStep

    data class Downloading(
        val release: AppRelease,
        val fraction: Float,
    ) : UpdateStep

    data class Ready(
        val release: AppRelease,
    ) : UpdateStep

    data class Installing(
        val release: AppRelease,
    ) : UpdateStep

    /** [release] is null when the check itself failed. */
    data class Failed(
        val release: AppRelease?,
    ) : UpdateStep
}

/** Android has one, and so does the installed Windows app; elsewhere Koin holds none and nothing about updates is shown. */
interface AppUpdater {
    val step: StateFlow<UpdateStep>

    /** Quiet unless [byHand]: a launch says nothing when there is nothing new or no connection. */
    fun check(byHand: Boolean)

    fun download(release: AppRelease)

    fun install(release: AppRelease)

    /** Puts it off until the next launch. */
    fun dismiss()
}

/**
 * Reads GitHub's answer about the latest release. Its tag is `b<versionCode>`. Null when it is not
 * newer than [installed], or when it carries no file ending in [kind] with a checksum to hold the
 * download to: a release made only for the phone is not one for the computer.
 */
internal fun newerRelease(
    json: String,
    installed: Long,
    kind: String = ".apk",
): AppRelease? =
    runCatching {
        val root = Json.parseToJsonElement(json).jsonObject
        val build = root["tag_name"]?.jsonPrimitive?.contentOrNull?.removePrefix("b")?.toLongOrNull() ?: return null
        if (build <= installed) return null
        val asset =
            root["assets"]?.jsonArray?.map { it.jsonObject }?.firstOrNull {
                it["name"]?.jsonPrimitive?.contentOrNull?.endsWith(kind) == true
            } ?: return null
        AppRelease(
            build = build,
            name = root["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            notes = root["body"]?.jsonPrimitive?.contentOrNull.orEmpty().replace("\r\n", "\n").trim(),
            url =
                asset["browser_download_url"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.startsWith("https://github.com/$JOSEO_REPOSITORY/releases/") } ?: return null,
            size = asset["size"]?.jsonPrimitive?.longOrNull ?: return null,
            sha256 =
                asset["digest"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase() ?: return null,
        )
    }.getOrNull()
