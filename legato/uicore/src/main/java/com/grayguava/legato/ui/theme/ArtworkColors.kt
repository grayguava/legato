package com.grayguava.legato.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val seedCache = ConcurrentHashMap<String, Int>()
private const val NO_COLOR = 0

/**
 * The dominant usable color of an artwork URL, for seeding a color scheme.
 * Null until it has been read, and for artwork without a usable color.
 * Results are cached per URL, so the same cover is only read once.
 */
@Composable
public fun rememberArtworkSeed(url: String?): Color? = artworkSeedState(url, url)

/** [rememberArtworkSeed] for a cover downloaded to a [file] on the phone. */
@Composable
public fun rememberArtworkFileSeed(file: File?): Color? =
    artworkSeedState(file?.let { "file:${it.absolutePath}" }, file)

@Composable
private fun artworkSeedState(key: String?, data: Any?): Color? {
    val context = LocalContext.current
    var seed by remember(key) { mutableStateOf(key?.let(seedCache::get)?.takeIf { it != NO_COLOR }?.let(::Color)) }
    LaunchedEffect(key) {
        if (key == null || data == null || seedCache.containsKey(key)) return@LaunchedEffect
        val argb = extractSeed(context, data)
        seedCache[key] = argb ?: NO_COLOR
        seed = argb?.let(::Color)
    }
    return seed
}

/** The cover, small, as a bitmap that can be read. */
private suspend fun smallArtwork(context: Context, data: Any): android.graphics.Bitmap? {
    val request = ImageRequest.Builder(context)
        .data(data)
        .size(128)
        .allowHardware(false)
        .build()
    val result = context.imageLoader.execute(request) as? SuccessResult ?: return null
    return runCatching { result.image.toBitmap() }.getOrNull()
}

private suspend fun extractSeed(context: Context, data: Any): Int? {
    val bitmap = smallArtwork(context, data) ?: return null
    return withContext(Dispatchers.Default) {
        runCatching {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            dominantColorArgb(pixels)
        }.getOrNull()
    }
}

/**
 * The majority colour of [pixels] (ARGB ints): each pixel votes in a bucket
 * by its colour direction (channels scaled so the strongest is 3) and a
 * four-step brightness tier, so every shade of one hue family votes
 * together instead of splitting across neighbours the way a gradient does
 * in a plain per-channel histogram. The fullest bucket wins outright —
 * ties go to the lowest bucket, so the same image always answers the same
 * colour — and the answer is that bucket's mean colour, lightened a tenth
 * toward white, opaque. Pixels
 * under half alpha are ignored; null when nothing usable remains.
 */
public fun dominantColorArgb(pixels: IntArray): Int? {
    val counts = IntArray(256)
    val sums = IntArray(256 * 3)
    for (p in pixels) {
        if ((p ushr 24) < 128) continue
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        val m = maxOf(r, g, b)
        val bucket = if (m == 0) {
            0
        } else {
            val nr = r * 3 / m
            val ng = g * 3 / m
            val nb = b * 3 / m
            val tier = m shr 6
            ((nr * 4 + ng) * 4 + nb) * 4 + tier
        }
        counts[bucket]++
        sums[bucket * 3] += r
        sums[bucket * 3 + 1] += g
        sums[bucket * 3 + 2] += b
    }
    var best = -1
    var bestCount = 0
    for (i in counts.indices) {
        if (counts[i] > bestCount) {
            bestCount = counts[i]
            best = i
        }
    }
    if (best < 0) return null
    // The winning mean, lightened a tenth toward white: the derived tones
    // built on it sit heavy otherwise.
    fun lightened(channelSum: Int): Int {
        val mean = channelSum / bestCount
        return mean + (255 - mean) * 10 / 100
    }
    val r = lightened(sums[best * 3])
    val g = lightened(sums[best * 3 + 1])
    val b = lightened(sums[best * 3 + 2])
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

/** The dominant colour of a captured clip frame, for re-tinting a page from the video itself. */
public fun frameDominantColor(frame: androidx.compose.ui.graphics.ImageBitmap): Color? {
    val bitmap = frame.asAndroidBitmap()
    if (bitmap.width <= 0 || bitmap.height <= 0) return null
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return dominantColorArgb(pixels)?.let { Color(it) }
}

/** How far apart two colours read, 0 (same) to about 1 (opposite corners). */
public fun colorDistance(a: Color, b: Color): Float {
    val dr = a.red - b.red
    val dg = a.green - b.green
    val db = a.blue - b.blue
    return kotlin.math.sqrt((dr * dr + dg * dg + db * db) / 3f)
}
