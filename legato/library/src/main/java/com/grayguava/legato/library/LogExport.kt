package com.grayguava.legato.library

import android.os.Build
import android.os.Process
import com.grayguava.legato.base.AppLog
import com.grayguava.legato.base.CrashLog
import com.grayguava.legato.library.BuildConfig
import com.grayguava.legato.library.account.AccountStore
import com.grayguava.legato.settings.AppSettings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The log for "Copy log" when reporting a problem: a short header, the app's
 * own lines from [AppLog], then the warnings and errors logcat holds for this
 * process. Info lines from logcat are left out; on Android 15 they are mostly
 * one line per frame from the view system. Cookies are never logged, and
 * lines carrying a stream URL are cut at the query so its signature doesn't
 * travel. A music server URL's token and salt are blanked out too.
 */
public object LogExport {
    /**
     * The export text. [hours] > 0 keeps only lines from the last [hours]
     * hours (app lines by their timestamps, logcat by its -T start time);
     * 0 is everything recent, as before.
     */
    public suspend fun recent(hours: Int = 0): String = withContext(Dispatchers.IO) {
        val header = buildString {
            appendLine("Legato ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})${if (BuildConfig.DEBUG) " debug" else ""}")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Signed in: ${AccountStore.signedIn.value}")
            appendLine("Settings: ${AppSettings.playback.value}")
        }
        val own = AppLog.snapshot()
            .filter { hours <= 0 || within(it, hours) }
            .joinToString("\n").takeLast(OWN_CHARS)
        val system = runCatching {
            val process = ProcessBuilder(logcatArgs(hours)).redirectErrorStream(true).start()
            process.inputStream.bufferedReader().use { it.readText() }.takeLast(SYSTEM_CHARS)
        }.getOrElse { "Couldn't read logcat: ${it.message}" }
        val crash = CrashLog.last()?.let { "\n\n== Last crash ==\n$it" }.orEmpty()
        val text = "$header\n== App log ==\n$own\n\n== System warnings and errors ==\n$system$crash"
        STREAM_QUERY.replace(text, "googlevideo.com/…").replace(SERVER_SECRET, "$1…")
    }

    /** Bytes of log this app keeps: the in-memory app log plus the kept crash. */
    public fun logSizeBytes(): Long = AppLog.sizeBytes() + CrashLog.sizeBytes()

    /** Forgets the kept log and crash. System logcat is not the app's to clear. */
    public fun clearLogs() {
        AppLog.clear()
        CrashLog.clear()
    }

    private fun logcatArgs(hours: Int): List<String> {
        val pid = Process.myPid().toString()
        return if (hours > 0) {
            val start = timeFormat().format(Date(System.currentTimeMillis() - hours * 3_600_000L))
            listOf("logcat", "-d", "-T", start, "--pid", pid, "*:W")
        } else {
            listOf("logcat", "-d", "-t", "400", "--pid", pid, "*:W")
        }
    }

    /** Whether the app line stamped [hours] hours ago or later. Unstamped lines stay. */
    private fun within(line: String, hours: Int): Boolean {
        if (line.length < TIME_LEN) return true
        val parsed = runCatching { timeFormat().parse(line.substring(0, TIME_LEN)) }.getOrNull() ?: return true
        fun stamp(millis: Long): Long {
            val c = Calendar.getInstance().apply { timeInMillis = millis }
            return c.get(Calendar.DAY_OF_YEAR) * 86_400_000L +
                c.get(Calendar.HOUR_OF_DAY) * 3_600_000L +
                c.get(Calendar.MINUTE) * 60_000L +
                c.get(Calendar.SECOND) * 1_000L +
                c.get(Calendar.MILLISECOND)
        }
        return stamp(parsed.time) >= stamp(System.currentTimeMillis() - hours * 3_600_000L)
    }

    // Fresh each call: SimpleDateFormat is not thread-safe and exports can overlap.
    private fun timeFormat() = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
    private const val TIME_LEN = 18

    private val STREAM_QUERY = Regex("""googlevideo\.com/\S*""")
    /** A music server URL's token, salt and password, which let anyone sign in to it. */
    private val SERVER_SECRET = Regex("""([?&](?:t|s|p)=)[^&\s]+""")
    // Clipboard and share intents travel through a 1 MB binder buffer.
    private const val OWN_CHARS = 80_000
    private const val SYSTEM_CHARS = 20_000
}
