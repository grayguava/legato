package com.grayguava.legato.base.update

import com.grayguava.legato.base.Http
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request

/** Where the app asks for its newest release. */
public const val RELEASES_API: String = "https://api.github.com/repos/grayguava/legato/releases/latest"

/** Where one release is asked for, by its tag. */
private const val RELEASE_TAG_API: String = "https://api.github.com/repos/grayguava/legato/releases/tags/"

/** A file a release carries: the name it was uploaded under and where to get it. */
@Serializable
public data class ReleaseFile(val name: String, val url: String, val bytes: Long = 0L)

/**
 * One published release: its version, every file it carries, and the notes it
 * published. The notes are empty for a release whose body was left blank, and
 * for one stored by a build that didn't keep them.
 */
@Serializable
public data class Release(
    val tag: String,
    val version: String,
    val files: List<ReleaseFile>,
    val body: String = "",
)

private val json = Json { ignoreUnknownKeys = true }

/** The newest release in [answer] from the github api, or null when the answer holds none. */
public fun parseRelease(answer: String): Release? {
    val root = runCatching { json.parseToJsonElement(answer) as JsonObject }.getOrNull() ?: return null
    val tag = root.string("tag_name")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val assets = runCatching { root["assets"]?.jsonArray }.getOrNull().orEmpty()
    val files = assets.mapNotNull { element ->
        val asset = element as? JsonObject ?: return@mapNotNull null
        val name = asset.string("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val url = asset.string("browser_download_url")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val bytes = asset.long("size")
        ReleaseFile(name, url, bytes)
    }
    val body = root.string("body").orEmpty()
    return Release(tag = tag, version = tag.removePrefix("v"), files = files, body = body)
}

private fun JsonObject.string(key: String): String? = runCatching { get(key)?.jsonPrimitive?.contentOrNull }.getOrNull()

private fun JsonObject.long(key: String): Long = runCatching { get(key)?.jsonPrimitive?.contentOrNull?.toLong() }.getOrNull() ?: 0L

/**
 * The apk a phone with [abis] should install, in the order the phone prefers
 * them: its own architecture first, the universal apk when the release carries
 * no build for it. Null when the release carries no apk at all.
 *
 * Two namings match, bare first: the future constant name `arm64-v8a.apk`
 * (so `/releases/latest/download/arm64-v8a.apk` always means the newest
 * build), then the legacy versioned forms in [namesAbiLegacy].
 */
public fun Release.apkFor(abis: List<String>): ReleaseFile? {
    for (abi in abis) {
        files.firstOrNull { it.namesAbiBare(abi) }?.let { return it }
        files.firstOrNull { it.namesAbiLegacy(abi) }?.let { return it }
    }
    files.firstOrNull { it.namesAbiBare("universal") }?.let { return it }
    return files.firstOrNull { it.namesAbiLegacy("universal") }
}

/** The future asset name: the architecture alone, constant across releases. */
private fun ReleaseFile.namesAbiBare(abi: String): Boolean = name == "$abi.apk"

/**
 * LEGACY asset naming (TODO(legacy-assets)): versioned names such as
 * `legato_1.2.3_arm64-v8a.apk`, matched on a separator before the
 * architecture so `x86_64`, which has one inside it, still counts. Kept
 * while releases transition to bare `<arch>.apk` names so installs on
 * older builds keep finding updates; remove this branch (and its fallback
 * in [apkFor]) once bare names have shipped for a few releases and the
 * audience has migrated.
 */
private fun ReleaseFile.namesAbiLegacy(abi: String): Boolean =
    name.endsWith(".apk") && (name.contains("-$abi.") || name.contains("_$abi."))

/**
 * The checksum file a release published for [apk]: the apk's own
 * `legato-1.0.0-arm64-v8a.apk.sha256` when the release carries one, otherwise
 * the single `.sha256` file that lists every apk's hash. Null when it publishes
 * no checksum at all.
 */
public fun Release.checksumAssetFor(apk: ReleaseFile): ReleaseFile? {
    files.firstOrNull { it.name == apk.name + ".sha256" }?.let { return it }
    files.firstOrNull { it.name == apk.name.removeSuffix(".apk") + ".sha256" }?.let { return it }
    return files.firstOrNull { it.name.endsWith(".sha256") && !it.name.endsWith(".apk.sha256") }
}

/**
 * The hash [text] holds for [apk]. A `sha256sum` line names its file — a hash,
 * two spaces, then the name, with a `./` or a `*` in front of it — and that is
 * how a file listing every apk is read. A file holding one hash and no name at
 * all was published for one apk, and is taken as that apk's.
 */
public fun checksumFor(text: String, apk: ReleaseFile): String? {
    for (line in text.lineSequence()) {
        val parts = line.trim().split(Regex("\\s+"), limit = 2)
        if (parts.size != 2) continue
        val hash = parts[0].lowercase()
        if (!hash.isSha256()) continue
        if (fileNameIn(parts[1]) == apk.name) return hash
    }
    val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
    if (lines.size == 1) {
        val lone = lines.single().trim().removePrefix("./").removePrefix("*")
        if (lone.isSha256()) return lone
    }
    return null
}

/** The file a checksum line names, without the `./` or `*` sha256sum may put in front of it. */
private fun fileNameIn(field: String): String =
    field.trim().removePrefix("*").removePrefix("./").removePrefix("*")

internal fun String.isSha256(): Boolean = length == 64 && all { it in "0123456789abcdef" }

/** Is [candidate] a later version than [current]? Both are three numbers, as in 1.0.5. */
public fun isNewerVersion(candidate: String, current: String): Boolean {
    val left = versionNumbers(candidate) ?: return false
    val right = versionNumbers(current) ?: return false
    for (index in 0..2) {
        if (left[index] != right[index]) return left[index] > right[index]
    }
    return false
}

/** 1.0.5 -> 10005, the same code the build gives that version. 0 when [version] isn't three numbers. */
public fun versionCodeOf(version: String): Int {
    val parts = versionNumbers(version) ?: return 0
    return parts[0] * 10_000 + parts[1] * 100 + parts[2]
}

private fun versionNumbers(version: String): List<Int>? {
    val parts = version.trim().removePrefix("v").split(".")
    if (parts.size != 3) return null
    return parts.map { it.toIntOrNull() ?: return null }
}

/** What asking github for the newest release came to. */
public sealed interface ReleaseLookup {
    /** Github answered with a release. */
    public data class Found(val release: Release) : ReleaseLookup

    /** The repository publishes no release yet. */
    public data object None : ReleaseLookup

    /** Github's rate limit for this network is spent. */
    public data object RateLimited : ReleaseLookup

    /** The call did not finish, and [detail] is what the network layer said. */
    public data class Failed(val detail: String) : ReleaseLookup
}

/**
 * Ask github for the latest release. Every way it can go is named, so a page
 * can say why it found nothing instead of blaming the connection for all of
 * them.
 */
public suspend fun fetchLatestRelease(url: String = RELEASES_API): ReleaseLookup = withContext(Dispatchers.IO) {
    val request = Request.Builder()
        .url(url)
        .header("Accept", "application/vnd.github+json")
        .header("X-GitHub-Api-Version", "2022-11-28")
        .build()
    try {
        Http.client.newCall(request).execute().use { response ->
            when {
                response.code == 404 -> ReleaseLookup.None
                response.code == 403 || response.code == 429 -> ReleaseLookup.RateLimited
                !response.isSuccessful -> ReleaseLookup.Failed("HTTP ${response.code}")
                response.body.contentLength() > MAX_ANSWER -> ReleaseLookup.Failed("The answer is larger than expected")
                else -> parseRelease(response.body.string())
                    ?.let(ReleaseLookup::Found)
                    ?: ReleaseLookup.Failed("The answer held no release")
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ReleaseLookup.Failed(e.javaClass.simpleName + ": " + (e.message ?: "no message"))
    }
}

/** Github's answer for one release is about 12 KB; anything near a megabyte is not that. */
private const val MAX_ANSWER = 1_048_576L

/**
 * The notes [version] published, read from its own release page. Null when
 * GitHub has no such release, or the call didn't finish; a caller with a cached
 * copy keeps it for that second case. Notes can be edited after a release, so
 * this is asked again on the first launch of the version rather than trusted
 * from the download.
 */
public suspend fun fetchReleaseNotes(version: String): String? = withContext(Dispatchers.IO) {
    for (tag in listOf("v$version", version)) {
        val request = Request.Builder()
            .url(RELEASE_TAG_API + tag)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()
        val body = try {
            Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful || response.body.contentLength() > MAX_ANSWER) return@use null
                parseRelease(response.body.string())?.body?.takeIf { it.isNotBlank() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (body != null) return@withContext body
    }
    null
}

/** The checksum file a release published. Null when the call fails. */
public suspend fun fetchChecksum(url: String): String? = runCatching { Http.text(url, limit = 16_384) }.getOrNull()
