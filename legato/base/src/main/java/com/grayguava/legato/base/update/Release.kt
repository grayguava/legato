package com.grayguava.legato.base.update

import com.grayguava.legato.base.Http
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** Where the app asks for its newest release. */
public const val RELEASES_API: String = "https://api.github.com/repos/grayguava/legato/releases/latest"

/** A file a release carries: the name it was uploaded under and where to get it. */
@Serializable
public data class ReleaseFile(val name: String, val url: String, val bytes: Long = 0L)

/** One published release: its version and every file it carries. */
@Serializable
public data class Release(val tag: String, val version: String, val files: List<ReleaseFile>)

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
    return Release(tag = tag, version = tag.removePrefix("v"), files = files)
}

private fun JsonObject.string(key: String): String? = runCatching { get(key)?.jsonPrimitive?.contentOrNull }.getOrNull()

private fun JsonObject.long(key: String): Long = runCatching { get(key)?.jsonPrimitive?.contentOrNull?.toLong() }.getOrNull() ?: 0L

/**
 * The apk a phone with [abis] should install, in the order the phone prefers
 * them: its own architecture first, the universal apk when the release carries
 * no build for it. Null when the release carries no apk at all.
 */
public fun Release.apkFor(abis: List<String>): ReleaseFile? {
    for (abi in abis) {
        files.firstOrNull { it.name.endsWith("-$abi.apk") }?.let { return it }
    }
    return files.firstOrNull { it.name.endsWith("-universal.apk") }
}

/**
 * The hash [text] holds for [apk], from the `sha256sum` lines the release
 * publishes: a hash, two spaces, then the file's name, with or without a `./`.
 */
public fun checksumFor(text: String, apk: ReleaseFile): String? {
    for (line in text.lineSequence()) {
        val parts = line.trim().split(Regex("\\s+"), limit = 2)
        if (parts.size != 2) continue
        val hash = parts[0].lowercase()
        if (hash.length != 64 || hash.any { it !in "0123456789abcdef" }) continue
        if (parts[1].trim().removePrefix("./") == apk.name) return hash
    }
    return null
}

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

/** Ask github for the latest release. Null when there is none, or when the call fails. */
public suspend fun fetchLatestRelease(url: String = RELEASES_API): Release? = runCatching {
    parseRelease(
        Http.text(
            url,
            headers = mapOf(
                "Accept" to "application/vnd.github+json",
                "X-GitHub-Api-Version" to "2022-11-28",
            ),
        ),
    )
}.getOrNull()

/** The checksum file a release published. Null when the call fails. */
public suspend fun fetchChecksum(url: String): String? = runCatching { Http.text(url, limit = 16_384) }.getOrNull()
