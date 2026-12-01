package com.grayguava.legato.base

import android.util.Log
import java.net.Inet4Address
import java.net.InetAddress
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.Source
import okio.buffer
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One OkHttp client for the whole app.
 *
 * This matters: googlevideo binds a stream URL to the connection context of
 * the `player` request that minted it. If Innertube and ExoPlayer used
 * separate HTTP stacks they could resolve to different addresses (v4 vs v6)
 * and the media fetch would come back 403. Sharing the client keeps DNS,
 * address family and connection pooling identical for both.
 *
 * That sharing has a cost the defaults don't budget for. Every request the
 * app makes — [Innertube]'s player/browse calls, NewPipe's own signature and
 * `next`-endpoint fetches,
 * [AudioCache][com.grayguava.legato.audio.playback.AudioCache]'s multi-megabyte
 * chunk downloads, and every [StreamResolver] probe — funnels through this
 * one client, and OkHttp's stock [Dispatcher] allows only 5 requests in
 * flight to a single host at a time. A track streaming while its successor
 * pre-caches is two or three of those requests already; a resolve running
 * alongside them queues behind whichever is occupying the rest — invisibly,
 * since a request stuck in OkHttp's queue and a slow server both just look
 * like a request that took several extra seconds. Sized well past anything
 * this app actually drives concurrently, so the queue is never the reason a
 * request was slow.
 */
public object Http {

    // ---- Temporary data-usage instrumentation --------------------------
    //
    // Added to answer, with real numbers instead of code-reading, which of
    // this app's network callers actually account for the reported data
    // usage (issue #48): every request funnels through this one client, so
    // a network interceptor here sees every byte the app receives,
    // regardless of which subsystem asked for it. Categorised by host —
    // googlevideo.com is YouTube's own audio bytes (and StreamResolver's
    // probes, distinguishable by their small actual read against a 2MB
    // Range ask), a canvas provider's CDN is motion artwork, youtube.com /
    // youtubei is API/extraction traffic. Grep logcat for "BCDataUsage"
    // during a play session; each line is one response with its actual
    // transferred bytes and the running total for its host.
    //
    // Left in place rather than deleted — the investigation this served is
    // not the last one this app will need — but off by default: flip to
    // true only while actively measuring. Wrapping every response body in a
    // counting source and writing a log line per request is not free, and
    // paying that on every install for a question already answered is the
    // wrong trade.
    private const val USAGE_LOGGING_ENABLED = false
    private const val USAGE_TAG = "BCDataUsage"
    private val usageTotals = ConcurrentHashMap<String, AtomicLong>()

    private class CountingSource(source: Source, private val onClose: (Long) -> Unit) :
        ForwardingSource(source) {
        private var bytes = 0L
        override fun read(sink: Buffer, byteCount: Long): Long {
            val read = super.read(sink, byteCount)
            if (read > 0) bytes += read
            return read
        }
        override fun close() {
            super.close()
            onClose(bytes)
        }
    }

    private class CountedBody(
        private val delegate: ResponseBody,
        private val counted: BufferedSource,
    ) : ResponseBody() {
        override fun contentType() = delegate.contentType()
        override fun contentLength() = delegate.contentLength()
        override fun source() = counted
    }

    private val usageInterceptor = okhttp3.Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        val body = response.body
        if (body == null) {
            response
        } else {
            val host = request.url.host
            val range = request.header("Range")
            val counting = CountingSource(body.source()) { bytes ->
                val total = usageTotals.computeIfAbsent(host) { AtomicLong() }.addAndGet(bytes)
                Log.d(
                    USAGE_TAG,
                    "$host ${request.method} ${request.url.encodedPath} " +
                        "range=$range status=${response.code} bytes=$bytes total[$host]=$total",
                )
            }.buffer()
            response.newBuilder().body(CountedBody(body, counting)).build()
        }
    }
    // ---- End temporary instrumentation ----------------------------------

    /**
     * Wikimedia (some artist photos) answers 403 to a generic client: its
     * policy asks every client to name itself and say where to reach whoever
     * runs it. Only its hosts are given this name; every other request keeps
     * the headers its caller set, YouTube's above all.
     */
    private val WIKIMEDIA_AGENT = "Legato (https://github.com/grayguava/legato) okhttp/${okhttp3.OkHttp.VERSION}"
    private val namedForWikimedia = okhttp3.Interceptor { chain ->
        val request = chain.request()
        val host = request.url.host
        val wikimedia = host == "wikimedia.org" || host.endsWith(".wikimedia.org") || host.endsWith(".wikipedia.org")
        if (wikimedia && request.header("User-Agent") == null) {
            chain.proceed(request.newBuilder().header("User-Agent", WIKIMEDIA_AGENT).build())
        } else {
            chain.proceed(request)
        }
    }

    /**
     * Connect over IPv4 only, for networks whose IPv6 is broken. A name that
     * comes back with a v6 address first otherwise pays a whole connect
     * timeout before the v4 one is tried, which is the difference between a
     * song starting and the app looking offline.
     *
     * One setting for every request, because all of them go through [client]:
     * Innertube, the media fetches, covers and lyrics alike. The sign-in page
     * is not covered; it resolves names inside Chromium, on its own.
     */
    @Volatile public var ipv4Only: Boolean = false

    /** The addresses [Dns] hands the client, with v6 dropped when [ipv4Only] is on. */
    internal fun overIpv4(all: List<InetAddress>): List<InetAddress> {
        if (!ipv4Only) return all
        return all.filterIsInstance<Inet4Address>().ifEmpty { all }
    }

    private object Ipv4FirstDns : Dns {
        override fun lookup(hostname: String): List<InetAddress> = overIpv4(Dns.SYSTEM.lookup(hostname))
    }

    public val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .dispatcher(Dispatcher().apply { maxRequestsPerHost = 16 })
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .dns(Ipv4FirstDns)
        .addInterceptor(namedForWikimedia)
        .apply { if (USAGE_LOGGING_ENABLED) addNetworkInterceptor(usageInterceptor) }
        .build()

    /**
     * A GET whose answer is read as text, bounded so an endless or enormous
     * body cannot use up memory. Throws when the request fails.
     *
     * The body is read to its end, however short it is: asking the reader for
     * exactly `limit` bytes throws when the answer is smaller than that, which
     * is every answer a checksum or a release lookup gets.
     *
     * Suspends: the call happens off the caller's thread, so it can be asked
     * for from the main one.
     */
    public suspend fun text(url: String, headers: Map<String, String> = emptyMap(), limit: Long = 1_048_576): String =
        withContext(Dispatchers.IO) {
            val request = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
                val stream = response.body?.byteStream() ?: throw IOException("Empty answer from $url")
                val answer = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var read = 0L
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    read += count
                    if (read > limit) throw IOException("The answer from $url is too large")
                    answer.write(buffer, 0, count)
                }
                answer.toByteArray().toString(Charsets.UTF_8)
            }
        }
}
