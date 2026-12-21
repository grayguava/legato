package com.grayguava.legato.base

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The app's own recent log lines, kept in memory for "Copy log".
 *
 * Reading them back out of logcat doesn't work on every phone: Android 15
 * logs a line per frame for every Compose window, and a few seconds of that
 * pushes every playback line out of the slice logcat hands back. So
 * [DebugLog], [TrackLog] and Media3's logger also write here.
 */
public object AppLog {
    private const val MAX_LINES = 4_000
    private const val MAX_TRACE_LINES = 14
    private val lines = ArrayDeque<String>()
    private val time = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Synchronized
    public fun add(level: Char, tag: String, message: String, error: Throwable? = null) {
        val line = buildString {
            append(time.format(Date())).append(' ').append(level).append(' ').append(tag).append(": ").append(message)
            if (error != null) {
                error.stackTraceToString().lineSequence().take(MAX_TRACE_LINES).forEach { append("\n    ").append(it.trim()) }
            }
        }
        lines.addLast(line)
        while (lines.size > MAX_LINES) lines.removeFirst()
    }

    @Synchronized
    public fun snapshot(): List<String> = lines.toList()

    /** Forgets every kept line (the diagnostics clear). */
    @Synchronized
    public fun clear() {
        lines.clear()
    }

    /** Bytes the kept lines take, for the diagnostics size. */
    @Synchronized
    public fun sizeBytes(): Long = lines.sumOf { it.toByteArray(Charsets.UTF_8).size.toLong() }
}
