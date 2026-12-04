package com.grayguava.legato.ui.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.grayguava.legato.base.Http
import com.grayguava.legato.base.update.Release
import com.grayguava.legato.base.update.ReleaseFile
import com.grayguava.legato.base.update.checksumAssetFor
import com.grayguava.legato.base.update.checksumFor
import com.grayguava.legato.base.update.fetchChecksum
import com.grayguava.legato.base.update.isNewerVersion
import com.grayguava.legato.base.update.versionCodeOf
import com.grayguava.legato.ui.BuildConfig
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import okhttp3.Request

/** What can go wrong between tapping "Download" and having an apk that will install. */
public enum class UpdateError {
    /** No connection, or the release's host could not be reached. */
    OFFLINE,

    /** The phone does not have room for the apk. */
    NO_SPACE,

    /** The release published no checksum for its apk, so its bytes can't be trusted. */
    NO_CHECKSUM,

    /** The release's checksum file could not be downloaded. */
    CHECKSUM_FETCH,

    /** The bytes that arrived were not the bytes the release published. */
    CHECKSUM,

    /** A package that isn't Legato, or a version not newer than this one. */
    WRONG_PACKAGE,

    /** A Legato apk, but not a newer one: an update never goes backwards. */
    OLD_APK,

    /** An apk signed with a different key than the installed app: Android will refuse it. */
    SIGNATURE,

    /** The release carries no apk this phone can install. */
    NO_APK,

    /** The repository has no published release yet. */
    NO_RELEASE,

    /** Github has answered too many times from this network in the last hour. */
    RATE_LIMIT,

    /** The installer could not take the file, or Android refused it. */
    INSTALL,

    /** The transfer stopped partway. */
    DOWNLOAD,
}

/** How a download ended: the apk's file in the cache, or why there isn't one. */
public sealed interface DownloadResult {
    public data class Done(val file: File) : DownloadResult

    public data class Failed(val reason: UpdateError) : DownloadResult
}

/**
 * The apks and release notes the update check keeps on disk: one file per
 * release and architecture, named as the release named it, so a retry costs no
 * data. Notes wait beside the apk until they have been shown.
 */
public object ApkCache {
    private const val FOLDER = "update_apks"

    /** Room left over after the apk, so a nearly full phone has somewhere to write its parts. */
    private const val SLACK = 16L * 1024 * 1024

    /** The version a cached apk's name carries, whatever separators the release put around it. */
    private val VERSION_IN_NAME = Regex("""(\d+)\.(\d+)\.(\d+)""")

    /** The prefix a cached release's notes go under; the version follows it. */
    private const val NOTES_PREFIX = "notes-"

    /** The installed name every published release carries; a debug build adds `.debug` to its own. */
    private const val RELEASE_PACKAGE = "com.grayguava.legato"

    /** The folder the downloaded apks wait in. */
    public fun directory(context: Context): File = File(context.cacheDir, FOLDER)

    /** Where [apk] of [release] is kept, whether or not it has been downloaded yet. */
    public fun file(context: Context, apk: ReleaseFile): File = File(directory(context), apk.name)

    /** Every apk and notes file the cache holds, in bytes. */
    public fun usedBytes(context: Context): Long =
        directory(context).listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L

    /** Deletes every apk and notes file the cache holds. A download in flight is left to fail on its own. */
    public fun clear(context: Context) {
        directory(context).listFiles()?.forEach { it.delete() }
    }

    /** Where [version]'s notes wait, whether or not they have been read yet. */
    public fun notesFile(context: Context, version: String): File = File(directory(context), "$NOTES_PREFIX$version.md")

    /** Keeps [body] as [version]'s notes, replacing any earlier copy. */
    public fun writeNotes(context: Context, version: String, body: String) {
        directory(context).mkdirs()
        runCatching { notesFile(context, version).writeText(body) }
    }

    /** [version]'s notes as they were kept, or null when none were. */
    public fun readNotes(context: Context, version: String): String? =
        notesFile(context, version).takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }

    /** Drops [version]'s notes once they have been shown. */
    public fun deleteNotes(context: Context, version: String) {
        notesFile(context, version).delete()
    }

    /**
     * Deletes apks of [installedVersion] or older. Called at startup so the
     * file from the update just installed doesn't sit in the cache for months.
     * Its notes stay until they have been shown; an older version's notes go.
     */
    public fun prune(context: Context, installedVersion: String) {
        val installed = versionCodeOf(installedVersion)
        directory(context).listFiles()?.forEach { file ->
            val version = VERSION_IN_NAME.find(file.name)?.value?.let(::versionCodeOf) ?: 0
            if (version == 0) return@forEach
            val notes = file.name.startsWith(NOTES_PREFIX)
            if (if (notes) version < installed else version <= installed) file.delete()
        }
    }

    /**
     * Downloads [apk] into the cache and checks it against the release's own
     * sha256 before it is given the file's real name. A file that fails any
     * check is deleted, and every launch starts from a cache that only holds
     * an apk that would install.
     */
    public suspend fun download(
        context: Context,
        release: Release,
        apk: ReleaseFile,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
    ): DownloadResult {
        val checksumAsset = release.checksumAssetFor(apk)
            ?: return DownloadResult.Failed(UpdateError.NO_CHECKSUM)
        val text = fetchChecksum(checksumAsset.url)
            ?: return DownloadResult.Failed(UpdateError.CHECKSUM_FETCH)
        val published = checksumFor(text, apk)
            ?: return DownloadResult.Failed(UpdateError.NO_CHECKSUM)

        val folder = directory(context).apply { mkdirs() }
        val target = File(folder, apk.name)
        val part = File(folder, "${apk.name}.part")
        part.delete()

        return withContext(Dispatchers.IO) {
            val call = Http.client.newCall(Request.Builder().url(apk.url).build())
            coroutineContext[Job]?.invokeOnCompletion { if (it is CancellationException) call.cancel() }
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) return@withContext DownloadResult.Failed(UpdateError.OFFLINE)
                    val body = response.body
                    val total = body.contentLength()
                    if (total > 0 && folder.usableSpace < total + SLACK) {
                        return@withContext DownloadResult.Failed(UpdateError.NO_SPACE)
                    }
                    val digest = MessageDigest.getInstance("SHA-256")
                    var written = 0L
                    body.byteStream().use { input ->
                        part.outputStream().buffered().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                written += read
                                onProgress(written, total)
                            }
                        }
                    }
                    if (total > 0 && written != total) {
                        part.delete()
                        return@withContext DownloadResult.Failed(UpdateError.DOWNLOAD)
                    }
                    val actual = digest.digest().joinToString("") { "%02x".format(it) }
                    if (actual != published) {
                        part.delete()
                        return@withContext DownloadResult.Failed(UpdateError.CHECKSUM)
                    }
                    when (val fault = faultOf(context, part)) {
                        null -> Unit
                        else -> {
                            part.delete()
                            return@withContext DownloadResult.Failed(fault)
                        }
                    }
                    if (!part.renameTo(target)) {
                        part.delete()
                        return@withContext DownloadResult.Failed(UpdateError.DOWNLOAD)
                    }
                    DownloadResult.Done(target)
                }
            } catch (e: CancellationException) {
                part.delete()
                throw e
            } catch (e: Exception) {
                part.delete()
                DownloadResult.Failed(UpdateError.OFFLINE)
            }
        }
    }

    /** What is wrong with [apk], if anything: a package of the wrong name, an old version, another key. */
    private fun faultOf(context: Context, apk: File): UpdateError? {
        val archive = runCatching { context.packageManager.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_META_DATA) }
            .getOrNull() ?: return UpdateError.WRONG_PACKAGE
        // A debug install is a different package under a different key, so the release's own apk
        // is the only one it can ever be offered. It is accepted here and refused at install time.
        val debugBuild = BuildConfig.DEBUG && archive.packageName == RELEASE_PACKAGE
        if (archive.packageName != context.packageName && !debugBuild) return UpdateError.WRONG_PACKAGE
        if (!isNewerVersion(versionNameOf(archive), BuildConfig.VERSION_NAME)) return UpdateError.OLD_APK
        if (BuildConfig.DEBUG) return null
        val installed = runCatching { context.packageManager.getPackageInfo(context.packageName, signatureFlags()) }.getOrNull()
        return if (installed != null && !sameSigner(installed, archive)) UpdateError.SIGNATURE else null
    }

    private fun versionNameOf(info: PackageInfo): String = info.versionName.orEmpty()

    private fun signatureFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES
        else PackageManager.GET_SIGNATURES

    /** Whether the apk carries the same signing certificate as the app already installed. */
    private fun sameSigner(installed: PackageInfo, apk: PackageInfo): Boolean {
        val left = signerOf(installed) ?: return true
        val right = signerOf(apk) ?: return true
        return left.contentEquals(right)
    }

    private fun signerOf(info: PackageInfo): ByteArray? {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return null
        val first = signatures.firstOrNull() ?: return null
        return MessageDigest.getInstance("SHA-256").digest(first.toByteArray())
    }
}
