package com.grayguava.legato.ui.components

import android.view.TextureView
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The clip's current frame at 128px, copied asynchronously off the decoder's
 * surface with [android.view.PixelCopy] — small enough that reading it back
 * off the GPU is not an event, big enough that averaging it is stable.
 * Null when the copy fails or brings back an empty/black frame.
 */
public suspend fun TextureView.captureFrame(): ImageBitmap? {
    val surfaceTexture = surfaceTexture ?: return null
    val bitmap = android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.ARGB_8888)
    val result = suspendCancellableCoroutine<Int> { continuation ->
        try {
            val surface = android.view.Surface(surfaceTexture)
            android.view.PixelCopy.request(surface, bitmap, { result ->
                surface.release()
                continuation.resume(result) { bitmap.recycle() }
            }, android.os.Handler(android.os.Looper.getMainLooper()))
        } catch (e: IllegalArgumentException) {
            continuation.resume(android.view.PixelCopy.ERROR_SOURCE_INVALID) { bitmap.recycle() }
        }
    }
    return if (result == android.view.PixelCopy.SUCCESS && bitmap.isUsableFrame()) {
        bitmap.asImageBitmap()
    } else {
        bitmap.recycle()
        null
    }
}

/** Whether a captured frame is a real picture, not an empty or black readback to flash into the backdrop. */
private fun android.graphics.Bitmap.isUsableFrame(): Boolean {
    if (width <= 0 || height <= 0) return false
    if ((getPixel(width / 2, height / 2) ushr 24) == 0) return false
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    var luminance = 0L
    for (pixel in pixels) {
        luminance += (((pixel shr 16) and 0xFF) * 299 + ((pixel shr 8) and 0xFF) * 587 + (pixel and 0xFF) * 114) / 1000
    }
    return luminance / pixels.size >= 4
}

/** Centre-crops this view's texture to fill it: the video scaled to cover, overflow cropped symmetrically. */
public fun TextureView.applyVideoCrop(w: Int, h: Int, videoSize: androidx.compose.ui.unit.IntSize?) {
    if (videoSize == null || videoSize.width <= 0 || w <= 0 || h <= 0) {
        setTransform(android.graphics.Matrix())
        return
    }
    val scale = maxOf(w.toFloat() / videoSize.width, h.toFloat() / videoSize.height)
    setTransform(android.graphics.Matrix().apply {
        setScale(scale, scale, w / 2f, h / 2f)
    })
}
