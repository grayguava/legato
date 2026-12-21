package com.grayguava.legato.base

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * The last crash, kept on the phone so "App diagnostics" can include it:
 * a crash otherwise leaves nothing to read once the app is open again. Only
 * the exception and its stack are written, the same as logcat would show.
 */
public object CrashLog {
    private var file: File? = null

    public fun install(context: Context) {
        val f = File(context.filesDir, "last-crash.txt")
        file = f
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                f.writeText("${java.util.Date()} on ${thread.name}\n${trace.take(MAX_CHARS)}")
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The last crash written, or null when there's been none. */
    public fun last(): String? = file?.takeIf { it.exists() }?.let { runCatching { it.readText() }.getOrNull() }

    /** Bytes the kept crash takes, for the diagnostics size. */
    public fun sizeBytes(): Long = file?.takeIf { it.exists() }?.length() ?: 0L

    /** Forgets the kept crash (the diagnostics clear). */
    public fun clear() {
        runCatching { file?.delete() }
    }

    private const val MAX_CHARS = 20_000
}
