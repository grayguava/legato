package com.grayguava.legato.source.local

import android.content.ContentUris
import android.content.Context
import android.annotation.SuppressLint
import android.net.Uri
import android.provider.MediaStore
import androidx.core.net.toUri
import com.grayguava.legato.base.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Audio files on the device, read from MediaStore. */
public object LocalMusic {
    public const val PREFIX: String = "local:"
    private val ALBUM_ART = "content://media/external/audio/albumart".toUri()

    public fun isLocal(videoId: String): Boolean = videoId.startsWith(PREFIX)

    public fun contentUri(videoId: String): Uri = ContentUris.withAppendedId(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        videoId.removePrefix(PREFIX).toLong(),
    )

    public suspend fun tracks(context: Context): List<Song> = withContext(Dispatchers.IO) {
        query(context)
    }

    // Lint's Recycle check doesn't see Kotlin's use {}, which closes the cursor.
    @SuppressLint("Recycle")
    private fun query(context: Context): List<Song> {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
        )
        val out = mutableListOf<Song>()
        val cursor = context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE",
        ) ?: return out
        cursor.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val duration = c.getLong(5)
                val artist = c.getString(2)?.takeUnless { it == "<unknown>" } ?: "Unknown artist"
                out += Song(
                    videoId = "$PREFIX$id",
                    title = c.getString(1).orEmpty(),
                    artist = artist,
                    thumbnailUrl = ContentUris.withAppendedId(ALBUM_ART, c.getLong(4)).toString(),
                    durationText = formatDuration(duration),
                    albumName = c.getString(3),
                )
            }
        }
        return out
    }

    private fun formatDuration(ms: Long): String {
        val s = ms / 1000
        return "%d:%02d".format(s / 60, s % 60)
    }
}
