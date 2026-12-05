package com.grayguava.legato.library

import android.content.Context
import com.grayguava.legato.base.Http
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Request

/**
 * Liked Music's cover: YouTube Music's own artwork for the auto playlist,
 * fetched once on first launch and kept in the app's files until uninstall,
 * so it is the same signed in, signed out, with songs or without.
 */
public object LikedCoverArt {
    private const val URL = "https://www.gstatic.com/youtube/media/ytm/images/pbg/liked-songs-delhi-1200.png"
    private const val NAME = "liked-cover.png"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _file = MutableStateFlow<File?>(null)
    /** The kept artwork, or null until it has been fetched. */
    public val file: StateFlow<File?> = _file.asStateFlow()
    private var trying = false

    /** Uses the kept copy, or fetches it; an offline first launch tries again next time. */
    public fun init(context: Context) {
        val target = File(context.filesDir, NAME)
        if (target.isFile && target.length() > 0) {
            _file.value = target
            return
        }
        if (trying) return
        trying = true
        scope.launch {
            val tmp = File(target.path + ".tmp")
            try {
                Http.client.newCall(Request.Builder().url(URL).build()).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    response.body?.byteStream()?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                }
                if (tmp.length() > 0 && tmp.renameTo(target)) _file.value = target
            } catch (_: Exception) {
                // Offline, or the link moved: the drawn tile shows until a later launch.
            } finally {
                tmp.delete()
                trying = false
            }
        }
    }
}
