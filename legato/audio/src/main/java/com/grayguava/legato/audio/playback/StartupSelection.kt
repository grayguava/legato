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
import kotlinx.coroutines.launch

/**
 * The stream a song starts on: always YouTube's own, chosen at once when the
 * item is opened, so nothing holds up the first sound. A verified addon copy
 * is looked for afterwards, in the background, and handed to [onAddonFound]
 * for a mid-play swap (the way BitChord's second look upgrades a track that
 * is already playing) instead of delaying the start on a catalogue search.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class StartupSelection(
    private val song: Song,
    private val original: Uri,
    private val scope: kotlinx.coroutines.CoroutineScope? = null,
    private val onAddonFound: (String, Uri) -> Unit = { _, _ -> },
) {
    private val mutex = Mutex()
    @Volatile var selected: Uri? = null
        private set
    suspend fun resolve(spec: DataSpec): DataSpec {
        val chosen = mutex.withLock {
            currentCoroutineContext().ensureActive()
            if (selected == null) {
                selected = original
                com.grayguava.legato.base.DebugLog.d("StartupSelection", "${song.videoId} starts on YouTube")
                scope?.launch {
                    val addon = runCatching { addonUpgrade() }.getOrNull() ?: return@launch
                    com.grayguava.legato.base.DebugLog.d("StartupSelection", "${song.videoId}: addon upgrade found in background")
                    onAddonFound(song.videoId, addon)
                }
            }
            selected!!
        }
        return spec.withUri(chosen)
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
