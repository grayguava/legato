package com.grayguava.legato.ui.update

import android.content.Context
import android.os.Build
import com.grayguava.legato.base.update.NotesSection
import com.grayguava.legato.base.update.Release
import com.grayguava.legato.base.update.ReleaseFile
import com.grayguava.legato.base.update.ReleaseLookup
import com.grayguava.legato.base.update.apkFor
import com.grayguava.legato.base.update.fetchLatestRelease
import com.grayguava.legato.base.update.fetchReleaseNotes
import com.grayguava.legato.base.update.isNewerVersion
import com.grayguava.legato.base.update.parseReleaseNotes
import com.grayguava.legato.base.update.versionCodeOf
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.BuildConfig
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where the app's own update stands. */
public sealed interface UpdatePhase {
    /** Nothing has been looked for yet. */
    public data object Idle : UpdatePhase

    /** Asking github which release is newest. */
    public data object Checking : UpdatePhase

    /** The newest release is this one. */
    public data object UpToDate : UpdatePhase

    /** A newer release is out and its apk isn't downloaded yet. */
    public data class Available(val release: Release, val apk: ReleaseFile) : UpdatePhase

    /** Its apk is on its way. */
    public data class Downloading(val release: Release, val apk: ReleaseFile, val done: Long, val total: Long) : UpdatePhase

    /** Its apk is in the cache, checked, and can be installed. */
    public data class Ready(val release: Release, val apk: ReleaseFile, val file: File) : UpdatePhase

    /** The last step failed, and what it was. [detail] is the network's own words, for a page or a log. */
    public data class Failed(val reason: UpdateError, val release: Release? = null, val detail: String? = null) : UpdatePhase
}

/**
 * The app's own update: looking for a newer release, downloading its apk into
 * the cache and handing that file to the system installer.
 *
 * Nothing here touches the network or the disk until someone asks: [start]
 * only restores what the last look found. Every cost — the download, the
 * install, the system permission — is a tap on the Updates page.
 */
public object UpdateStore {
    /** Two looks within this much time are one look: a fast string of cold starts asks github once. */
    private const val LOOK_EVERY_MS = 15 * 60 * 1000L

    private var app: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var busy: Job? = null

    private val _phase = MutableStateFlow<UpdatePhase>(UpdatePhase.Idle)
    public val phase: StateFlow<UpdatePhase> = _phase.asStateFlow()

    private val _waiting = MutableStateFlow(false)
    /** Whether a newer release is known, whether or not its offer was put off: the dot on the account button. */
    public val waiting: StateFlow<Boolean> = _waiting.asStateFlow()

    /** A release's notes, waiting to be read after the update that brought them. */
    public data class WhatsNew(val version: String, val sections: List<NotesSection>)

    private val _whatsNew = MutableStateFlow<WhatsNew?>(null)
    /** The first launch of a new version, once its notes are in hand; null when there is nothing to show. */
    public val whatsNew: StateFlow<WhatsNew?> = _whatsNew.asStateFlow()

    /** Restores the last look's result and looks again at startup, when the setting allows it. */
    public fun start(context: Context) {
        if (app != null) return
        app = context.applicationContext
        val appContext = app ?: return
        scope.launch {
            ApkCache.prune(appContext, BuildConfig.VERSION_NAME)
            restore(appContext)
            markLaunch()
            loadNotes(appContext)
            val updates = AppSettings.updates.value
            if (updates.checkOnStartup && System.currentTimeMillis() - updates.lastCheckedAt > LOOK_EVERY_MS) {
                look(appContext, quiet = true)
            }
        }
        scope.launch {
            InstallResults.outcomes.collect { outcome ->
                if (outcome is InstallOutcome.Refused) {
                    val release = (_phase.value as? UpdatePhase.Ready)?.release
                    val reason = if (outcome.reason.contains("INCOMPATIBLE", true) || outcome.reason.contains("signature", true)) {
                        UpdateError.SIGNATURE
                    } else {
                        UpdateError.INSTALL
                    }
                    _phase.value = UpdatePhase.Failed(reason, release)
                }
            }
        }
    }

    /** Looks for a newer release now. [quiet] keeps a failure to itself, as at startup. */
    public fun check(context: Context? = null, quiet: Boolean = false) {
        val appContext = context?.applicationContext ?: app ?: return
        if (busy?.isActive == true) return
        busy = scope.launch { look(appContext, quiet) }
    }

    /** Downloads the offered release's apk into the cache. */
    public fun download(context: Context? = null) {
        val appContext = context?.applicationContext ?: app ?: return
        val release = when (val current = _phase.value) {
            is UpdatePhase.Available -> current.release
            is UpdatePhase.Failed -> current.release
            else -> null
        } ?: return
        if (busy?.isActive == true) return
        busy = scope.launch {
            val apk = release.apkFor(Build.SUPPORTED_ABIS.toList()) ?: run {
                _phase.value = UpdatePhase.Failed(UpdateError.NO_APK, release)
                return@launch
            }
            fetch(appContext, UpdatePhase.Available(release, apk))
        }
    }

    /** Hands the downloaded apk to the system installer, asking for the permission first when it is missing. */
    public fun install(context: Context) {
        val ready = _phase.value as? UpdatePhase.Ready ?: return
        if (!ApkInstaller.canRequest(context)) {
            ApkInstaller.openPermission(context)
            return
        }
        if (busy?.isActive == true) return
        busy = scope.launch {
            if (!ApkInstaller.install(context, ready.file)) {
                _phase.value = UpdatePhase.Failed(UpdateError.INSTALL, ready.release)
            }
        }
    }

    /** Puts off this version's Home offer; a newer one asks again. */
    public fun postpone() {
        val release = ((_phase.value as? UpdatePhase.Available)?.release) ?: return
        AppSettings.updateUpdates { it.copy(postponedVersion = versionCodeOf(release.version)) }
    }

    /** Closes the what's-new popup and settles this version's notes for good. */
    public fun dismissWhatsNew() {
        val version = _whatsNew.value?.version ?: return
        _whatsNew.value = null
        AppSettings.updateUpdates { it.copy(pendingNotesVersion = "") }
        app?.let { ApkCache.deleteNotes(it, version) }
    }

    /** Deletes the downloaded apks, putting a ready install back to "Download". */
    public fun clearCache(context: Context) {
        if (_phase.value is UpdatePhase.Downloading) return
        ApkCache.clear(context)
        val ready = _phase.value as? UpdatePhase.Ready ?: return
        _phase.value = UpdatePhase.Available(ready.release, ready.apk)
    }

    /**
     * Notes that this launch follows an update rather than a fresh install.
     * The version stays pending until its notes have been shown, so a launch
     * with no connection asks again next time.
     */
    private fun markLaunch() {
        val settings = AppSettings.updates.value
        val current = BuildConfig.VERSION_NAME
        if (settings.lastRunVersion == current) return
        val updated = settings.lastRunVersion.isNotEmpty() && !BuildConfig.DEBUG
        AppSettings.updateUpdates {
            it.copy(
                lastRunVersion = current,
                pendingNotesVersion = if (updated) current else it.pendingNotesVersion,
            )
        }
    }

    /** Reads the pending version's notes, from its release page when it can, then the cache. */
    private suspend fun loadNotes(context: Context) {
        val version = AppSettings.updates.value.pendingNotesVersion
        if (version.isEmpty()) return
        val cached = ApkCache.readNotes(context, version)
        // Asked again even when cached: notes are sometimes edited after a release,
        // and the cache is what a launch without a connection falls back to.
        val fresh = fetchReleaseNotes(version)
        if (fresh != null) ApkCache.writeNotes(context, version, fresh)
        val body = fresh ?: cached ?: return
        val sections = parseReleaseNotes(body)
        if (sections.isEmpty()) {
            AppSettings.updateUpdates { it.copy(pendingNotesVersion = "") }
            return
        }
        _whatsNew.value = WhatsNew(version, sections)
    }

    private fun restore(context: Context) {        val found = AppSettings.updates.value.found ?: return
        if (!isNewerVersion(found.version, BuildConfig.VERSION_NAME)) return
        _waiting.value = true
        val apk = found.apkFor(Build.SUPPORTED_ABIS.toList()) ?: run {
            _phase.value = UpdatePhase.Failed(UpdateError.NO_APK, found)
            return
        }
        val file = ApkCache.file(context, apk)
        _phase.value = if (file.exists() && file.length() > 0) {
            UpdatePhase.Ready(found, apk, file)
        } else {
            UpdatePhase.Available(found, apk)
        }
    }

    private suspend fun look(context: Context, quiet: Boolean) {
        val before = _phase.value
        _phase.value = UpdatePhase.Checking
        val release = when (val lookup = fetchLatestRelease()) {
            is ReleaseLookup.Failed -> {
                // A look that didn't finish says nothing about the release.
                _phase.value = if (quiet) before else UpdatePhase.Failed(UpdateError.OFFLINE, detail = lookup.detail)
                return
            }
            ReleaseLookup.RateLimited -> {
                _phase.value = if (quiet) before else UpdatePhase.Failed(UpdateError.RATE_LIMIT)
                return
            }
            ReleaseLookup.None -> {
                _phase.value = if (quiet) before else UpdatePhase.Failed(UpdateError.NO_RELEASE)
                return
            }
            is ReleaseLookup.Found -> lookup.release
        }
        AppSettings.updateUpdates { it.copy(lastCheckedAt = System.currentTimeMillis()) }
        if (!isNewerVersion(release.version, BuildConfig.VERSION_NAME)) {
            AppSettings.updateUpdates { it.copy(found = null) }
            _waiting.value = false
            _phase.value = before.takeIf { it is UpdatePhase.Ready && it.release.version == release.version } ?: UpdatePhase.UpToDate
            return
        }
        AppSettings.updateUpdates { it.copy(found = release) }
        // Kept beside the apk, so the first launch of it has the notes even offline.
        if (release.body.isNotBlank()) ApkCache.writeNotes(context, release.version, release.body)
        _waiting.value = true
        val apk = release.apkFor(Build.SUPPORTED_ABIS.toList()) ?: run {
            _phase.value = UpdatePhase.Failed(UpdateError.NO_APK, release)
            return
        }
        val file = ApkCache.file(context, apk)
        _phase.value = if (file.exists() && file.length() > 0) {
            UpdatePhase.Ready(release, apk, file)
        } else {
            UpdatePhase.Available(release, apk)
        }
    }

    private suspend fun fetch(context: Context, offered: UpdatePhase.Available) {
        val release = offered.release
        val apk = offered.apk
        _phase.value = UpdatePhase.Downloading(release, apk, 0, apk.bytes)
        val result = ApkCache.download(context, release, apk) { done, total ->
            _phase.value = UpdatePhase.Downloading(release, apk, done, if (total > 0) total else apk.bytes)
        }
        _phase.value = when (result) {
            is DownloadResult.Done -> UpdatePhase.Ready(release, apk, result.file)
            is DownloadResult.Failed -> UpdatePhase.Failed(result.reason, release)
        }
    }
}
