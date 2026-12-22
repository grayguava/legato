package com.grayguava.legato.audio.playback

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.datasource.DataSpec
import com.grayguava.legato.addonservice.AddonService
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.base.model.durationMillis
import com.grayguava.legato.settings.AppSettings
import com.grayguava.sourcegato.api.addons.AddonQualityTier
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * The stream a song starts on. It is YouTube's own, chosen when the item is
 * opened; the player holds the choice while the song is being prepared.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class StartupSelection(
    private val song: Song,
    private val original: Uri,
) {
    private val mutex = Mutex()
    @Volatile var selected: Uri? = null
        private set
    suspend fun resolve(spec: DataSpec): DataSpec = mutex.withLock {
        currentCoroutineContext().ensureActive()
        if (selected == null) {
            val addon = addonUpgrade()
            if (addon != null) {
                selected = addon
                com.grayguava.legato.base.DebugLog.d("StartupSelection", "${song.videoId} starts on an addon stream")
            } else {
                selected = original
                com.grayguava.legato.base.DebugLog.d("StartupSelection", "${song.videoId} starts on YouTube")
            }
        }
        spec.withUri(selected!!)
    }

    /**
     * A verified addon stream for this song at the lossless tier, or null.
     * Direct files only in this phase: a packaged (HLS/DASH) stream needs
     * its mime decided when the media source is built, before this resolve
     * runs, so those fall through to YouTube for now.
     */
    private suspend fun addonUpgrade(): Uri? {
        val tier = AddonService.tierFor(AppSettings.effectiveAudioQuality.maxKbps)
        if (tier != AddonQualityTier.LOSSLESS) return null
        val found = try {
            AddonService.findUpgrade(song.title, song.artist, song.durationMillis().takeIf { it > 0 }, tier)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return null
        val url = found.url ?: return null
        return url.toUri()
    }
}

internal fun startupToken(uri: Uri): String? = if (videoIdOf(uri) != null) uri.getQueryParameter("startup") else null
internal fun withoutStartup(uri: Uri): Uri = uri.buildUpon().clearQuery().apply {
    uri.queryParameterNames.filterNot { it == "startup" }.forEach { name ->
        uri.getQueryParameters(name).forEach { appendQueryParameter(name, it) }
    }
}.build()
internal fun youtubeFallbackUri(id: String, upgraded: Boolean = false): Uri = streamUri(id, upgraded).buildUpon().appendQueryParameter("fallback", "youtube").build()
