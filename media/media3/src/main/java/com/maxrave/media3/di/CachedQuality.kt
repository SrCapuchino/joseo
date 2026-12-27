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
package com.maxrave.media3.di

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.SimpleCache
import com.maxrave.common.AudioStep
import com.maxrave.domain.extension.now
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.domain.repository.StreamRepository
import com.maxrave.ktorext.network.AppNetwork
import com.maxrave.logger.Logger
import com.maxrave.media3.extension.isFullyCached
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.lastOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Lets a song leave the quality it was first heard in.
 *
 * What the player keeps on disk stays in the quality it was stored in, so a song heard once in low
 * sounded low for ever, whatever the settings say. One file cannot hold two qualities, so the old one is
 * dropped whole, and only:
 * - as the song starts, never while it plays ([RECENT] since anything read it);
 * - on a network that costs nothing, and never with Downloaded music only;
 * - when the better one is at hand. Until then the song plays at once as it is, and its link is looked
 *   up meanwhile for the next time.
 */
internal class CachedQuality(
    private val bytes: CachedBytes,
    private val dataStoreManager: DataStoreManager,
    private val streamRepository: StreamRepository,
    private val clock: () -> Long = System::nanoTime,
) {
    private val lastRead = ConcurrentHashMap<String, Long>()

    /**
     * Called for every piece of [mediaId]'s sound about to be read. True when the song is about to play
     * worse than it could, and its better link should be looked up.
     */
    suspend fun beforeReading(
        mediaId: String,
        position: Long,
    ): Boolean {
        val before = lastRead.put(mediaId, clock())
        if (position != 0L || (before != null && clock() - before < RECENT)) return false
        if (AppNetwork.current.offlineOnly || !bytes.any(mediaId)) return false
        // A download is the user's own, in the quality they chose for it.
        if (bytes.isDownload(mediaId)) return false
        val cached = bytes.itag(mediaId)
        if (!streamRepository.canSoundBetter(dataStoreManager, cached)) return false

        // Half a song needs the network to go on anyway: it starts again in the right quality.
        if (!bytes.whole(mediaId)) {
            bytes.drop(mediaId)
            return false
        }
        val stored = streamRepository.getNewFormat(mediaId).lastOrNull()
        val link = stored?.audioUrl?.takeIf { stored.expiredTime > now() } ?: return true
        if (!streamRepository.storedFormatFitsNetwork(dataStoreManager, mediaId, isVideo = false)) return true
        // Looked up already, and the song does not come any better than this.
        if (AudioStep.of(itagOfUrl(link)) <= AudioStep.of(cached)) return false
        if (streamRepository.is403Url(link).firstOrNull() != false) return true
        bytes.drop(mediaId)
        return false
    }

    private companion object {
        /** Longer than a piece lasts: 5 MiB in low are about ten minutes, and a pause can come between. */
        const val RECENT = 60L * 60 * 1_000_000_000
    }
}

/** What the caches hold of a song's sound. */
internal interface CachedBytes {
    fun any(mediaId: String): Boolean

    fun whole(mediaId: String): Boolean

    fun itag(mediaId: String): Int?

    fun isDownload(mediaId: String): Boolean

    fun drop(mediaId: String)
}

@UnstableApi
internal class PlayerCachedBytes(
    private val playerCache: SimpleCache,
    private val downloadCache: SimpleCache,
) : CachedBytes {
    override fun any(mediaId: String) = playerCache.getCachedSpans(mediaId).isNotEmpty()

    override fun whole(mediaId: String) = playerCache.isFullyCached(mediaId, 0L)

    override fun itag(mediaId: String) = cachedStreamItag(playerCache, mediaId)

    override fun isDownload(mediaId: String) = downloadCache.getCachedSpans(mediaId).isNotEmpty()

    override fun drop(mediaId: String) {
        Logger.i("CachedQuality", "$mediaId: its itag ${itag(mediaId)} copy makes way for a better one")
        playerCache.removeResource(mediaId)
        // The length outlives the bytes while anything holds the entry, and it is the old file's.
        runCatching {
            playerCache.applyContentMetadataMutations(mediaId, ContentMetadataMutations().remove(ContentMetadata.KEY_CONTENT_LENGTH))
        }
    }
}
